package cat.mona.kittin.compiler.ir

import cat.mona.kittin.compiler.ir.utils.IrUtils.extensionReceiver
import cat.mona.kittin.compiler.ir.utils.IrUtils.markPendingKotlinMetadataRemoval
import cat.mona.kittin.compiler.ir.utils.IrUtils.wrapInVararg
import cat.mona.kittin.compiler.utils.KittinMixinGenerated
import cat.mona.kittin.compiler.utils.Names
import cat.mona.kittin.compiler.utils.Names.classId
import cat.mona.kittin.compiler.utils.Names.plus
import cat.mona.kittin.compiler.utils.recordLookupUsage
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.descriptors.DescriptorVisibilities
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.fir.descriptors.FirPackageFragmentDescriptor
import org.jetbrains.kotlin.ir.IrStatement
import org.jetbrains.kotlin.ir.UNDEFINED_OFFSET
import org.jetbrains.kotlin.ir.builders.declarations.addFunction
import org.jetbrains.kotlin.ir.builders.declarations.addValueParameter
import org.jetbrains.kotlin.ir.builders.declarations.buildClass
import org.jetbrains.kotlin.ir.builders.declarations.buildReceiverParameter
import org.jetbrains.kotlin.ir.declarations.IrDeclarationWithName
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrParameterKind
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.createExpressionBody
import org.jetbrains.kotlin.ir.declarations.impl.IrFileImpl
import org.jetbrains.kotlin.ir.expressions.IrTypeOperator
import org.jetbrains.kotlin.ir.expressions.impl.IrAnnotationImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrCallImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrClassReferenceImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrConstImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrConstantArrayImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrConstructorCallImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrGetValueImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrThrowImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrTypeOperatorCallImpl
import org.jetbrains.kotlin.ir.expressions.impl.fromSymbolOwner
import org.jetbrains.kotlin.ir.symbols.IrClassifierSymbol
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classOrFail
import org.jetbrains.kotlin.ir.types.classifierOrFail
import org.jetbrains.kotlin.ir.types.defaultType
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.ir.util.NaiveSourceBasedFileEntryImpl
import org.jetbrains.kotlin.ir.util.addChild
import org.jetbrains.kotlin.ir.util.addFile
import org.jetbrains.kotlin.ir.util.constructors
import org.jetbrains.kotlin.ir.util.createThisReceiverParameter
import org.jetbrains.kotlin.ir.util.defaultType
import org.jetbrains.kotlin.ir.util.getAnnotation
import org.jetbrains.kotlin.ir.util.hasAnnotation
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.visitors.IrElementTransformerVoid
import org.jetbrains.kotlin.ir.visitors.transformChildrenVoid
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.Name
import kotlin.String

val registerInvokerExtensions: KittinModuleProcessor = { moduleFragment, pluginContext, config, collector ->
    val collection: InvokerCollection = mutableMapOf()
    moduleFragment.transformChildrenVoid(InvokerCollector(collection))
    createInvokerFiles(
        config.mixinPackage,
        collection,
        pluginContext,
        moduleFragment,
        config.modId,
        collector
    )
    moduleFragment.transformChildrenVoid(InvokerBodyTransformer(collection, pluginContext))
}

data class InvokerKey(
    val parameters: List<IrType>,
    val name: String,
    val returnType: IrType,
    val isStatic: Boolean,
)

val IrSimpleFunction.invokerKey get() = InvokerKey(
    this.parameters.filterNot { it.kind == IrParameterKind.ExtensionReceiver }.map { it.type },
    getAnnotation(Names.Invoker)?.getConstArgument<String>("name") ?: name.toString(),
    returnType,
    companionExtensionClass != null
)

class InvokerTarget(
    val usedSymbols: MutableSet<IrDeclarationWithName> = mutableSetOf(),
    var function: IrSimpleFunction? = null,
) {
    constructor(key: InvokerKey) : this()
}

typealias InvokerCollection = MutableMap<IrType, MutableMap<InvokerKey, InvokerTarget>>

class InvokerCollector(
    val collection: InvokerCollection,
) : IrElementTransformerVoid() {
    override fun visitSimpleFunction(declaration: IrSimpleFunction): IrStatement = declaration.apply {
        if (!declaration.hasAnnotation(Names.Invoker)) return@apply
        val type = declaration.parameters.extensionReceiver?.type ?: declaration.companionExtensionClass?.defaultType
        ?: return@apply

        val collection = collection.computeIfAbsent(type) { mutableMapOf() }
        val invokerKey = declaration.invokerKey
        collection.computeIfAbsent(invokerKey, ::InvokerTarget).usedSymbols.add(declaration)
    }
}

class InvokerBodyTransformer(
    val collection: InvokerCollection,
    val pluginContext: IrPluginContext,
) : IrElementTransformerVoid() {
    override fun visitSimpleFunction(declaration: IrSimpleFunction): IrStatement = declaration.apply {
        val type = declaration.parameters.extensionReceiver?.type ?: declaration.companionExtensionClass?.defaultType ?: return@apply

        val invoker = collection[type]?.get(declaration.invokerKey) ?: return@apply
        val function = invoker.function ?: return@apply

        declaration.body = pluginContext.irFactory.createExpressionBody(
            IrCallImpl(UNDEFINED_OFFSET, UNDEFINED_OFFSET, declaration.returnType, function.symbol).apply {
                val offset = if (function.dispatchReceiverParameter != null) {
                    val receiver = declaration.parameters.extensionReceiver ?: error("'extensionReceiver' must not be null")
                    this.dispatchReceiver = IrTypeOperatorCallImpl(
                        -1,
                        -1,
                        function.dispatchReceiverParameter?.type!!,
                        IrTypeOperator.CAST,
                        function.dispatchReceiverParameter?.type!!,
                        IrGetValueImpl(-1, -1, receiver.symbol)
                    )
                    1
                } else 0

                declaration.parameters.filter { it.kind != IrParameterKind.ExtensionReceiver }.forEachIndexed { index, parameter ->
                    this.arguments[index + offset] = IrGetValueImpl(
                        UNDEFINED_OFFSET,
                        UNDEFINED_OFFSET,
                        parameter.symbol
                    )
                }
            }
        )
        declaration.isExternal = false
    }
}

context(configuration: CompilerConfiguration)
fun createInvokerFiles(
    mixinPackage: FqName,
    collection: InvokerCollection,
    pluginContext: IrPluginContext,
    moduleFragment: IrModuleFragment,
    modId: String,
    callback: (FqName) -> Unit,
) {
    collection.forEach { [type, targets] ->
        createInvokerFile(
            mixinPackage,
            type, targets,
            pluginContext,
            moduleFragment,
            modId,
            callback,
        )
    }
}

context(configuration: CompilerConfiguration)
fun createInvokerFile(
    mixinPackage: FqName,
    target: IrType,
    collection: MutableMap<InvokerKey, InvokerTarget>,
    pluginContext: IrPluginContext,
    moduleFragment: IrModuleFragment,
    modId: String,
    callback: (FqName) -> Unit,
) {
    val targetOwner = target.classOrFail.owner
    val name = Name.identifier(targetOwner.kotlinFqName.toString().replace(".", "_") + "Invoker")
    IrFileImpl(
        NaiveSourceBasedFileEntryImpl("/$name"),
        FirPackageFragmentDescriptor(mixinPackage + "invokers", moduleFragment.descriptor),
        moduleFragment
    ).apply {
        attributeOwnerId = this
        val finder = pluginContext.finderForSource(this)
        val invoker = pluginContext.irFactory.buildClass {
            visibility = DescriptorVisibilities.PUBLIC
            this.name = name
            this.modality = Modality.ABSTRACT
            kind = ClassKind.INTERFACE
            this.origin = KittinMixinGenerated
        }.apply {
            createThisReceiverParameter()
        }

        invoker.markPendingKotlinMetadataRemoval(finder)

        val mixinSymbol = finder.findClass(Names.mixinAnnotation.classId)!!
        invoker.annotations += IrAnnotationImpl.fromSymbolOwner(
            mixinSymbol.typeWith(),
            mixinSymbol.constructors.single()
        ).apply {
            arguments[0] = IrClassReferenceImpl(-1, -1, type, targetOwner.symbol, target.type).wrapInVararg(pluginContext)
        }

        collection.forEach { [key, target] ->

            target.usedSymbols.forEach {
                this.recordLookupUsage(it)
            }

            val function = pluginContext.irFactory.addFunction(invoker) {
                this.name = Name.identifier("$modId-${key.name}-invoker")
                this.modality = Modality.ABSTRACT
                this.visibility = DescriptorVisibilities.PUBLIC
                this.origin = KittinMixinGenerated
                this.returnType = key.returnType
            }

            if (!key.isStatic) {
                function.parameters += function.buildReceiverParameter {
                    this.type = invoker.defaultType
                    this.origin = KittinMixinGenerated
                }
            } else {
                val finder = finder
                val assertionError = finder.findClass(Names.AssertionError.classId)!!
                function.modality = Modality.OPEN
                function.body = pluginContext.irFactory.createExpressionBody(
                    IrThrowImpl(
                        UNDEFINED_OFFSET, UNDEFINED_OFFSET, assertionError.defaultType,
                        IrConstructorCallImpl(
                            UNDEFINED_OFFSET, UNDEFINED_OFFSET,
                            assertionError.defaultType,
                            assertionError.constructors.first { it.owner.parameters.isEmpty() },
                            0,
                            0,
                        )
                    )
                )
            }

            key.parameters.forEachIndexed { index, type ->
                function.addValueParameter {
                    this.type = type
                    this.name = Name.identifier("parameter$index")
                }
            }


            val accessorSymbol = finder.findClass(Names.mixinInvoker.classId)!!
            function.annotations += IrAnnotationImpl.fromSymbolOwner(
                accessorSymbol.typeWith(),
                accessorSymbol.constructors.single()
            ).apply {
                arguments[0] =
                     IrConstImpl.string(
                        UNDEFINED_OFFSET,
                        UNDEFINED_OFFSET,
                        pluginContext.irBuiltIns.stringType,
                        key.name
                    )
            }


            target.function = function
        }
        addChild(invoker)
        moduleFragment.addFile(this)
        callback(invoker.kotlinFqName)
    }

}