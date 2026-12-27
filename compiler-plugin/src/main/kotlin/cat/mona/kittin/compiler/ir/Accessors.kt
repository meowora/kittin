package cat.mona.kittin.compiler.ir

import cat.mona.kittin.compiler.ir.utils.IrUtils.extensionReceiver
import cat.mona.kittin.compiler.utils.KittinMixinGenerated
import cat.mona.kittin.compiler.utils.Names
import cat.mona.kittin.compiler.utils.Names.classId
import cat.mona.kittin.compiler.utils.Names.plus
import cat.mona.kittin.compiler.utils.Names.unaryPlus
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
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
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrParameterKind
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.createExpressionBody
import org.jetbrains.kotlin.ir.declarations.impl.IrFileImpl
import org.jetbrains.kotlin.ir.expressions.IrAnnotation
import org.jetbrains.kotlin.ir.expressions.IrConst
import org.jetbrains.kotlin.ir.expressions.IrTypeOperator
import org.jetbrains.kotlin.ir.expressions.impl.IrAnnotationImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrCallImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrClassReferenceImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrConstImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrConstructorCallImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrGetValueImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrThrowImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrTypeOperatorCallImpl
import org.jetbrains.kotlin.ir.expressions.impl.fromSymbolOwner
import org.jetbrains.kotlin.ir.symbols.IrSimpleFunctionSymbol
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
import org.jetbrains.kotlin.ir.util.properties
import org.jetbrains.kotlin.ir.visitors.IrElementTransformerVoid
import org.jetbrains.kotlin.ir.visitors.transformChildrenVoid
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.Name


inline fun <reified T> IrAnnotation.getConstArgument(name: String): T? {
    val expression = argumentMapping?.get(Name.identifier(name)) as? IrConst
    return expression?.value as? T
}

fun registerAccessorExtensions(moduleFragment: IrModuleFragment, pluginContext: IrPluginContext) {
    val collection: AccessorCollection = mutableMapOf()
    moduleFragment.transformChildrenVoid(AccessorCollector(collection, pluginContext))
    createAccessorFiles(
        +"cat.mona.test",
        collection,
        pluginContext,
        moduleFragment,
        "test",
    ) {
        println(it)
    }
    moduleFragment.transformChildrenVoid(AccessorTransformer(collection, pluginContext))
}

enum class AccessorType(val annotation: ClassId) {
    SETTER(Names.Accessor.classId),
    GETTER(Names.Accessor.classId),
}

data class AccessorTarget(
    val name: String,
    val type: IrType,
    val accessorType: AccessorType,
    val isStatic: Boolean,
    var function: IrSimpleFunctionSymbol? = null,
)
typealias AccessorCollection = MutableMap<IrType, MutableSet<AccessorTarget>>

class AccessorCollector(val collection: AccessorCollection, pluginContext: IrPluginContext) :
    IrElementTransformerVoid() {

    override fun visitProperty(declaration: IrProperty) = declaration.apply {
        val annotation = declaration.getAnnotation(Names.Accessor) ?: return@apply
        val name = annotation.getConstArgument<String>("name") ?: declaration.name.toString()

        declaration.getter?.let {

            val receiver =
                it.parameters.extensionReceiver?.type ?: it.companionExtensionClass?.defaultType ?: return@let

            collection.computeIfAbsent(receiver) { mutableSetOf() }.add(
                AccessorTarget(name, it.returnType, AccessorType.GETTER, it.companionExtensionClass != null)
            )
        }

        declaration.setter?.let {
            val receiver =
                it.parameters.extensionReceiver?.type ?: it.companionExtensionClass?.defaultType ?: return@let

            collection.computeIfAbsent(receiver) { mutableSetOf() }.add(
                AccessorTarget(
                    name, it.parameters.find {
                        it.kind == IrParameterKind.Regular
                    }!!.type,
                    AccessorType.SETTER,
                    it.companionExtensionClass != null
                )
            )
        }
    }
}

class AccessorTransformer(val collection: AccessorCollection, val pluginContext: IrPluginContext) :
    IrElementTransformerVoid() {
    override fun visitProperty(declaration: IrProperty): IrStatement = declaration.apply {
        val annotation = declaration.getAnnotation(Names.Accessor) ?: return@apply
        val name = annotation.getConstArgument<String>("name") ?: declaration.name.toString()

        declaration.backingField = null

        declaration.getter?.let {
            val receiver = it.parameters.extensionReceiver?.type ?: it.companionExtensionClass?.defaultType ?: return@let
            val targets = collection[receiver.type] ?: return@let
            val type = it.returnType
            val target =
                targets.find { target -> target.name == name && target.accessorType == AccessorType.GETTER && target.type.classifierOrFail == type.classifierOrFail }
                    ?: return@let
            val targetFunction = target.function ?: return@let

            it.body = pluginContext.irFactory.createExpressionBody(
                IrCallImpl(
                    UNDEFINED_OFFSET, UNDEFINED_OFFSET,
                    it.returnType,
                    targetFunction
                ).apply {
                    if (it.companionExtensionClass == null) {
                        val receiver = it.parameters.extensionReceiver ?: error("'extensionReceiver' must not be null")
                        dispatchReceiver = IrTypeOperatorCallImpl(
                            -1,
                            -1,
                            targetFunction.owner.dispatchReceiverParameter?.type!!,
                            IrTypeOperator.CAST,
                            targetFunction.owner.dispatchReceiverParameter?.type!!,
                            IrGetValueImpl(-1, -1, receiver.symbol)
                        )
                    }
                })
            it.isExternal = false
        }

        declaration.setter?.let {
            val receiver = it.parameters.extensionReceiver?.type ?: it.companionExtensionClass?.defaultType ?: return@let
            val targets = collection[receiver.type] ?: return@let
            val type = it.parameters.find {
                it.kind == IrParameterKind.Regular
            }!!.type

            val target =
                targets.find { target -> target.name == name && target.accessorType == AccessorType.SETTER && target.type.classifierOrFail == type.classifierOrFail }
                    ?: return@let
            val targetFunction = target.function ?: return@let

            it.body = pluginContext.irFactory.createExpressionBody(
                IrCallImpl(
                    UNDEFINED_OFFSET, UNDEFINED_OFFSET,
                    it.returnType,
                    targetFunction
                ).apply {
                    if (it.companionExtensionClass == null) {
                        val receiver = it.parameters.extensionReceiver ?: error("'extensionReceiver' must not be null")
                        dispatchReceiver = IrTypeOperatorCallImpl(
                            -1,
                            -1,
                            targetFunction.owner.dispatchReceiverParameter?.type!!,
                            IrTypeOperator.CAST,
                            targetFunction.owner.dispatchReceiverParameter?.type!!,
                            IrGetValueImpl(-1, -1, receiver.symbol)
                        )
                    }
                    arguments[if (it.companionExtensionClass == null) 1 else 0] = IrGetValueImpl(
                        UNDEFINED_OFFSET,
                        UNDEFINED_OFFSET,
                        it.parameters.first { it.kind == IrParameterKind.Regular }.symbol
                    )
                })
            it.isExternal = false
        }
    }

}

fun createAccessorFiles(
    mixinPackage: FqName,
    collection: AccessorCollection,
    pluginContext: IrPluginContext,
    moduleFragment: IrModuleFragment,
    modId: String,
    callback: (FqName) -> Unit,
) {
    collection.forEach { [type, targets] ->
        createAccessorFile(
            mixinPackage,
            type, targets,
            pluginContext,
            moduleFragment,
            modId,
            callback,
        )
    }
}

fun createAccessorFile(
    mixinPackage: FqName,
    target: IrType,
    collection: Set<AccessorTarget>,
    pluginContext: IrPluginContext,
    moduleFragment: IrModuleFragment,
    modId: String,
    callback: (FqName) -> Unit,
) {
    val targetOwner = target.classOrFail.owner
    val name = Name.identifier(targetOwner.name.toString() + "Accessor")
    IrFileImpl(
        NaiveSourceBasedFileEntryImpl("/$name"),
        FirPackageFragmentDescriptor(mixinPackage + "accessors", moduleFragment.descriptor),
        moduleFragment
    ).apply {
        attributeOwnerId = this
        val accessor = pluginContext.irFactory.buildClass {
            visibility = DescriptorVisibilities.PUBLIC
            this.name = name
            this.modality = Modality.ABSTRACT
            kind = ClassKind.INTERFACE
            this.origin = KittinMixinGenerated
        }.apply {
            createThisReceiverParameter()
        }

        val mixinSymbol = pluginContext.finderForSource(this).findClass(Names.mixinAnnotation.classId)!!
        accessor.annotations += IrAnnotationImpl.fromSymbolOwner(
            mixinSymbol.typeWith(),
            mixinSymbol.constructors.single()
        )
            .apply {
                arguments[0] = IrClassReferenceImpl(-1, -1, type, targetOwner.symbol, target.type)
            }

        collection.forEach { target: AccessorTarget ->
            val function = pluginContext.irFactory.addFunction(accessor) {
                this.name = Name.identifier("$modId-${target.name}-${target.accessorType.name.lowercase()}")
                this.modality = Modality.ABSTRACT
                this.visibility = DescriptorVisibilities.PUBLIC
                this.origin = KittinMixinGenerated
                if (target.accessorType == AccessorType.GETTER) {
                    this.returnType = target.type
                } else {
                    this.returnType = pluginContext.irBuiltIns.unitType
                }
            }

            if (!target.isStatic) {
                function.parameters += function.buildReceiverParameter {
                    this.type = accessor.defaultType
                    this.origin = KittinMixinGenerated
                }
            } else {
                val finder = pluginContext.finderForSource(this)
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

            if (target.accessorType == AccessorType.SETTER) {
                function.addValueParameter {
                    this.name = Name.identifier("value")
                    this.type = target.type
                    this.origin = KittinMixinGenerated
                }
            }

            targetOwner.properties.find { it.name.toString() == target.name }?.let { backingField ->
                if (backingField.modality == Modality.FINAL) {
                    val finalSymbol = pluginContext.finderForSource(this).findClass(Names.mixinFinal.classId)!!
                    function.annotations += IrAnnotationImpl.fromSymbolOwner(
                        finalSymbol.typeWith(),
                        finalSymbol.constructors.single()
                    )
                }
            }

            val accessorSymbol = pluginContext.finderForSource(this).findClass(Names.mixinAccessor.classId)!!
            function.annotations += IrAnnotationImpl.fromSymbolOwner(
                accessorSymbol.typeWith(),
                accessorSymbol.constructors.single()
            ).apply {
                arguments[0] =
                    IrConstImpl.string(
                        UNDEFINED_OFFSET,
                        UNDEFINED_OFFSET,
                        pluginContext.irBuiltIns.stringType,
                        target.name
                    )
            }

            target.function = function.symbol
        }
        addChild(accessor)
        moduleFragment.addFile(this)
    }

}