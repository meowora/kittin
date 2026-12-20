package cat.mona.kittin.compiler.ir

import cat.mona.kittin.compiler.KittinConstants.isOriginalDispatchParameter
import cat.mona.kittin.compiler.KittinConstants.kittinAnnotation
import cat.mona.kittin.compiler.KittinConstants.kittinShadow
import cat.mona.kittin.compiler.KittinConstants.mixinFieldAccessor
import cat.mona.kittin.compiler.KittinConstants.mixinFieldFunction
import cat.mona.kittin.compiler.KittinConstants.not
import cat.mona.kittin.compiler.KittinConstants.plus
import cat.mona.kittin.compiler.KittinGenerated
import cat.mona.kittin.compiler.utils.report
import cat.mona.kittin.compiler.utils.withoutDispatch
import cat.mona.kittin.compiler.utils.withoutExtension
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSeverity
import org.jetbrains.kotlin.descriptors.ClassKind
import org.jetbrains.kotlin.descriptors.DescriptorVisibilities
import org.jetbrains.kotlin.descriptors.Modality
import org.jetbrains.kotlin.fir.descriptors.FirPackageFragmentDescriptor
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.IrStatement
import org.jetbrains.kotlin.ir.builders.declarations.IrValueParameterBuilder
import org.jetbrains.kotlin.ir.builders.declarations.addFunction
import org.jetbrains.kotlin.ir.builders.declarations.addValueParameter
import org.jetbrains.kotlin.ir.builders.declarations.buildClass
import org.jetbrains.kotlin.ir.builders.declarations.buildReceiverParameter
import org.jetbrains.kotlin.ir.declarations.IrClass
import org.jetbrains.kotlin.ir.declarations.IrDeclarationWithName
import org.jetbrains.kotlin.ir.declarations.IrField
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrMutableAnnotationContainer
import org.jetbrains.kotlin.ir.declarations.IrParameterKind
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.declarations.createExpressionBody
import org.jetbrains.kotlin.ir.declarations.impl.IrFileImpl
import org.jetbrains.kotlin.ir.expressions.IrCall
import org.jetbrains.kotlin.ir.expressions.IrClassReference
import org.jetbrains.kotlin.ir.expressions.IrConst
import org.jetbrains.kotlin.ir.expressions.IrTypeOperator
import org.jetbrains.kotlin.ir.expressions.impl.IrCallImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrGetValueImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrTypeOperatorCallImpl
import org.jetbrains.kotlin.ir.symbols.IrValueSymbol
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classFqName
import org.jetbrains.kotlin.ir.types.classOrFail
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.ir.util.NaiveSourceBasedFileEntryImpl
import org.jetbrains.kotlin.ir.util.addChild
import org.jetbrains.kotlin.ir.util.addFile
import org.jetbrains.kotlin.ir.util.createThisReceiverParameter
import org.jetbrains.kotlin.ir.util.deepCopyWithSymbols
import org.jetbrains.kotlin.ir.util.defaultType
import org.jetbrains.kotlin.ir.util.dump
import org.jetbrains.kotlin.ir.util.functions
import org.jetbrains.kotlin.ir.util.getAnnotation
import org.jetbrains.kotlin.ir.util.getArgumentsWithIr
import org.jetbrains.kotlin.ir.util.getOwnerIfBound
import org.jetbrains.kotlin.ir.util.getSourceFile
import org.jetbrains.kotlin.ir.util.getValueArgument
import org.jetbrains.kotlin.ir.util.hasAnnotation
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.util.sourceElement
import org.jetbrains.kotlin.ir.visitors.IrElementTransformerVoid
import org.jetbrains.kotlin.ir.visitors.IrTransformer
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.Name
import java.util.*


data class MixinFieldMetadata(
    val initializer: IrField,
    val field: IrProperty,
    val getter: List<IrValueParameterWrapper>? = null,
    val setter: List<IrValueParameterWrapper>? = null,
)

data class MixinMethodMetadata(
    val function: IrSimpleFunction,
)

typealias MixinCollector = MutableMap<IrType?, MutableSet<MixinMethodMetadata>>
typealias MixinFields = MutableMap<IrType?, MutableSet<MixinFieldMetadata>>

interface MixinData {
    val kind: MixinKind
    val mixinClass: IrType

    fun copy(kind: MixinKind = this.kind, mixinClass: IrType = this.mixinClass): MixinData
}

object EmptyMixinData : MixinData {
    override val kind: MixinKind get() = MixinKind.Unknown
    override val mixinClass: IrType get() = TODO()
    override fun copy(kind: MixinKind, mixinClass: IrType): MixinData = MixinDataImpl(kind, mixinClass)
}

class MixinDataImpl(
    override val kind: MixinKind,
    override val mixinClass: IrType,
) : MixinData {
    override fun copy(kind: MixinKind, mixinClass: IrType): MixinData = MixinDataImpl(kind, mixinClass)

}

enum class MixinKind {
    Mixin,
    Accessor,
    Unknown
}

fun <T> T.getShadowName(): String where T : IrMutableAnnotationContainer, T : IrDeclarationWithName {
    return (getAnnotation(!kittinShadow)?.getArgumentsWithIr()?.find { (key) ->
        key.name.asString() == "value"
    }?.second as IrConst?)?.value?.toString() ?: this.name.asString()
}

class MixinVisitor(val context: KittinGenerationContext, val pluginContext: IrPluginContext) : IrTransformer<MixinData>() {
    override fun visitClass(declaration: IrClass, data: MixinData): IrStatement {
        if (declaration.hasAnnotation(kittinAnnotation)) {
            val annotation = declaration.getAnnotation(!kittinAnnotation)!!
            val expression = annotation.getValueArgument(Name.identifier("value")) as IrClassReference

            return super.visitClass(declaration, MixinDataImpl(kind = MixinKind.Mixin, mixinClass = expression.classType))
        }
        return super.visitClass(declaration, data)
    }

    override fun visitProperty(declaration: IrProperty, data: MixinData): IrStatement {
        if (data.kind != MixinKind.Mixin) return super.visitProperty(declaration, data)

        if (declaration.visibility == DescriptorVisibilities.INTERNAL) {
            val initializer = declaration.backingField!!
            declaration.backingField = null

            declaration.getter?.mixinFieldFunction = true
            declaration.setter?.mixinFieldFunction = true

            context.fields.register(
                data.mixinClass,
                MixinFieldMetadata(
                    initializer,
                    declaration,
                    declaration.getter?.parameters?.withoutDispatch()?.map(::IrValueParameterWrapper),
                    declaration.setter?.parameters?.withoutDispatch()?.map(::IrValueParameterWrapper),
                ),
            )

            return super.visitProperty(declaration, data)
        }

        if (declaration.hasAnnotation(kittinShadow)) {
            declaration.getter?.annotations += declaration.annotations
            declaration.setter?.annotations += declaration.annotations

            return super.visitProperty(declaration, data.copy(kind = MixinKind.Accessor))
        }
        return super.visitProperty(declaration, data)
    }

    override fun visitSimpleFunction(declaration: IrSimpleFunction, data: MixinData): IrStatement {
        if (data.kind == MixinKind.Unknown) return super.visitSimpleFunction(declaration, data)

        if (declaration.hasAnnotation(kittinShadow) || data.kind == MixinKind.Accessor) {
            val classId = data.mixinClass
            context.accessors.register(
                classId,
                AccessorMetadata.of(
                    declaration.getShadowName(),
                    true,
                    declaration.returnType,
                    declaration.parameters,
                    if (data.kind == MixinKind.Accessor) {
                        if (declaration.returnType == pluginContext.irBuiltIns.unitType) {
                            AccessorType.SETTER
                        } else {
                            AccessorType.GETTER
                        }
                    } else {
                        AccessorType.INVOKER
                    },
                ),
            )

            return super.visitSimpleFunction(declaration, data)
        }

        if (declaration.visibility == DescriptorVisibilities.INTERNAL && data.kind == MixinKind.Mixin) {
            context.mixins.register(data.mixinClass, MixinMethodMetadata(declaration))
            return super.visitSimpleFunction(declaration, data)
        }

        return super.visitSimpleFunction(declaration, data)
    }
}

class MixinFieldAccessTransform : IrTransformer<Optional<IrValueParameter>?>() {
    override fun visitClass(declaration: IrClass, data: Optional<IrValueParameter>?): IrStatement {
        if (declaration.hasAnnotation(kittinAnnotation)) {
            return super.visitClass(declaration, Optional.empty())
        }
        return super.visitClass(declaration, data)
    }

    override fun visitCall(expression: IrCall, data: Optional<IrValueParameter>?): IrElement {
        data.takeIf { expression.symbol.owner.mixinFieldFunction == true }?.ifPresent {
            for ((parameter, _) in expression.getArgumentsWithIr()) {
                if (parameter.kind != IrParameterKind.DispatchReceiver) continue
                expression.arguments[parameter] = IrGetValueImpl(-1, -1, it.symbol)
            }
        }

        return super.visitCall(expression, data)
    }

    override fun visitSimpleFunction(declaration: IrSimpleFunction, data: Optional<IrValueParameter>?): IrStatement {
        if (declaration.visibility == DescriptorVisibilities.INTERNAL) {
            val dispatchReceiver = declaration.parameters.find { it.kind == IrParameterKind.DispatchReceiver } ?: return super.visitSimpleFunction(declaration, data)
            return super.visitSimpleFunction(declaration, Optional.of(dispatchReceiver))
        }

        return super.visitSimpleFunction(declaration, data)
    }
}


class MixinFieldTransform(val irLookup: MutableMap<IrType, IrType>, val pluginContext: IrPluginContext) : IrTransformer<MixinFieldTransform.MixinFieldData>() {
    data class MixinFieldData(
        val type: IrType? = null,
        val property: IrProperty? = null,
        val dispatchToExtensionReceiver: Pair<IrValueSymbol, IrValueSymbol>? = null,
    )

    override fun visitClass(declaration: IrClass, data: MixinFieldData): IrStatement {
        if (declaration.hasAnnotation(kittinAnnotation)) {
            val annotation = declaration.getAnnotation(!kittinAnnotation)!!
            val expression = annotation.getValueArgument(Name.identifier("value")) as IrClassReference

            return super.visitClass(
                declaration,
                data.copy(
                    type = expression.classType,
                ),
            )
        }
        return super.visitClass(declaration, data)
    }

    override fun visitProperty(declaration: IrProperty, data: MixinFieldData): IrStatement {
        return super.visitProperty(
            declaration,
            data.copy(
                property = declaration,
            ),
        )
    }

    override fun visitSimpleFunction(declaration: IrSimpleFunction, data: MixinFieldData): IrStatement {
        run {
            val property = data.property ?: return@run
            val data = data.type ?: return@run
            val type = irLookup[data] ?: return@run
            val typeAccessorFunctions = type.classOrFail.functions.toList()
            val accessorFunction = typeAccessorFunctions.find {
                val owner = it.getOwnerIfBound() ?: return@find false
                owner.mixinFieldAccessor == property
                    && owner.returnType == declaration.returnType
                    && owner.parameters.withoutDispatch().map { it.type }.toTypedArray().contentEquals(declaration.parameters.withoutDispatch().map { it.type }.toTypedArray())
            } ?: return@run
            val accessorFunctionImpl = accessorFunction.getOwnerIfBound() ?: return@run

            val parameter = declaration.parameters.find {
                it.kind == IrParameterKind.DispatchReceiver
            } ?: return@run

            parameter.type = data

            val factory = pluginContext.irFactory

            val casted = IrTypeOperatorCallImpl(
                -1, -1, type, IrTypeOperator.CAST, type,
                IrGetValueImpl(-1, -1, parameter.symbol),
            )

            declaration.body = factory.createExpressionBody(
                IrCallImpl(
                    -1,
                    -1,
                    accessorFunctionImpl.returnType,
                    accessorFunctionImpl.symbol,
                ).apply {
                    for ((index, parameter) in declaration.parameters.withoutDispatch().withoutExtension().withIndex()) {
                        arguments[1 + index] = IrGetValueImpl(-1, -1, parameter.symbol)
                    }

                    arguments[0] = casted
                },
            )
            parameter.kind = IrParameterKind.Regular
            parameter.isOriginalDispatchParameter = true
        }

        val dispatch = declaration.parameters.find { it.kind == IrParameterKind.DispatchReceiver }?.symbol
        val extension = declaration.parameters.find { it.kind == IrParameterKind.ExtensionReceiver }?.symbol

        val dispatchAndExtension = run {
            (dispatch ?: return@run null) to (extension ?: return@run null)
        }

        return super.visitSimpleFunction(
            declaration,
            data.copy(
                dispatchToExtensionReceiver = dispatchAndExtension,
            ),
        )
    }

    override fun visitCall(expression: IrCall, data: MixinFieldData): IrElement {
        val dispatchAndExtension = data.dispatchToExtensionReceiver ?: return super.visitCall(expression, data)

        if (expression.symbol.owner.mixinFieldFunction == true) run {
            expression.arguments[expression.symbol.owner.parameters.find { it.isOriginalDispatchParameter } ?: return@run ] = IrGetValueImpl(-1, -1, dispatchAndExtension.second)
        }

        return super.visitCall(expression, data)
    }
}

class IrMixinFieldInvokerTransformer(val lookup: Map<IrType, IrType>, val pluginContext: IrPluginContext) : IrTransformer<List<IrSimpleFunction>>() {

    override fun visitClass(declaration: IrClass, data: List<IrSimpleFunction>): IrStatement {
        if (declaration.hasAnnotation(kittinAnnotation)) {
            val type = lookup[declaration.defaultType] ?: return super.visitClass(declaration, data)


            val annotation = declaration.getAnnotation(!kittinAnnotation)!!
            val expression = annotation.getValueArgument(Name.identifier("value")) as IrClassReference

            //return super.visitClass(declaration, )
        }
        return super.visitClass(declaration, emptyList())
    }


}

class MixinTransformer(val pluginContext: IrPluginContext, val typeLookup: Map<IrType, IrType>) : IrElementTransformerVoid() {


}

object MixinGenerator {

    fun collect(accessors: KittinGenerationContext, moduleFragment: IrModuleFragment, pluginContext: IrPluginContext) {
        moduleFragment.transformChildren(MixinVisitor(accessors, pluginContext), EmptyMixinData)
    }

    fun createAccessorFiles(
        pluginContext: IrPluginContext,
        context: KittinGenerationContext,
        modPackage: FqName,
        moduleFragment: IrModuleFragment,
        modId: String,
    ) {
        for ((type, metadata) in context.fields) {

            val name = !(type!!.classFqName!!.shortNameOrSpecial().asString() + "Accessor")

            pluginContext.messageCollector.report(CompilerMessageSeverity.STRONG_WARNING, (modPackage + (name.asString())).toString())
            moduleFragment.addFile(
                IrFileImpl(
                    fileEntry = NaiveSourceBasedFileEntryImpl(name = name.asString()),
                    packageFragmentDescriptor = FirPackageFragmentDescriptor(modPackage, moduleFragment.descriptor),
                ).apply {
                    attributeOwnerId = this
                    val accessor = pluginContext.irFactory.buildClass {
                        visibility = DescriptorVisibilities.PUBLIC
                        this.name = name
                        this.modality = Modality.ABSTRACT
                        kind = ClassKind.INTERFACE
                        this.origin = KittinGenerated
                    }.apply {
                        createThisReceiverParameter()
                    }
                    context.mixinFieldAccessorMap[type] = accessor.defaultType

                    metadata.forEach { (backingField, property, getter, setter) ->
                        val name = property.name.asString()

                        listOfNotNull(
                            getter?.let { it to "getter" },
                            setter?.let { it to "setter" },
                        ).forEach { (parameters, type) ->

                            val accessorFunction = pluginContext.irFactory.addFunction(accessor) {
                                this.name = Name.identifier(
                                    $$"kittin$generated$$$type$$$modId$$$name$$${property.parent.kotlinFqName.toString().replace(".", "$")}$L$${
                                        property.let {
                                            it.getSourceFile()?.getLineNumber(it.sourceElement()?.startOffset ?: -1) ?: -1
                                        }
                                    }",
                                )
                                if (type != "setter")
                                    this.returnType = backingField.type
                                else
                                    this.returnType = pluginContext.irBuiltIns.unitType
                                this.modality = Modality.ABSTRACT
                                this.visibility = DescriptorVisibilities.PUBLIC
                                this.origin = KittinGenerated
                            }

                            accessorFunction.parameters += accessorFunction.buildReceiverParameter {
                                this.type = accessor.typeWith()
                                this.origin = KittinGenerated
                            }

                            for ((parameter) in parameters) {
                                if (parameter.kind == IrParameterKind.ExtensionReceiver) continue
                                accessorFunction.addValueParameter {
                                    this.name = parameter.name
                                    this.updateFrom(parameter)
                                    this.origin = KittinGenerated
                                }
                            }

                            accessorFunction.mixinFieldAccessor = property
                        }
                    }

                    addChild(accessor)
                },
            )
        }

    }

    fun createMixinFiles(
        pluginContext: IrPluginContext,
        context: KittinGenerationContext,
        modPackage: FqName,
        moduleFragment: IrModuleFragment,
        modId: String,
    ) {
        for ((type, metadata) in context.mixins) {
            val name = !(type!!.classFqName!!.shortNameOrSpecial().asString() + "Mixin")

            pluginContext.messageCollector.report(CompilerMessageSeverity.STRONG_WARNING, (modPackage + (name.asString())).toString())
            pluginContext.messageCollector.report(CompilerMessageSeverity.STRONG_WARNING, "meow")
            moduleFragment.addFile(
                IrFileImpl(
                    fileEntry = NaiveSourceBasedFileEntryImpl(name = name.asString()),
                    packageFragmentDescriptor = FirPackageFragmentDescriptor(modPackage, moduleFragment.descriptor),
                ).apply {
                    attributeOwnerId = this
                    val accessor = pluginContext.irFactory.buildClass {
                        visibility = DescriptorVisibilities.PUBLIC
                        this.name = name
                        kind = ClassKind.CLASS
                        this.origin = KittinGenerated
                    }.apply {
                        createThisReceiverParameter()
                    }
                    context.mixinFieldAccessorMap[type] = accessor.defaultType

                    metadata.forEach { (function) ->

                        val parent = function.parent.kotlinFqName.toString().replace(".", "$")
                        val line = function.let {
                            it.getSourceFile()?.getLineNumber(it.sourceElement()?.startOffset ?: -1) ?: -1
                        }
                        function.deepCopyWithSymbols().apply {
                            this.name = Name.identifier($$"kittin$bridge$$$modId$$$function$$$parent$L$$line")
                            this.returnType = pluginContext.irBuiltIns.unitType
                            val mixinFunction = this
                            /*this.body = pluginContext.irFactory.createExpressionBody(
                                IrCallImpl(
                                    -1,
                                    -1,
                                    function.returnType,
                                    function.symbol,
                                ).apply {
                                    mixinFunction.parameters.withoutDispatch()

                                    for ((index, parameter) in function.parameters.withoutDispatch().withoutExtension().withIndex()) {
                                        arguments[1 + index] = IrGetValueImpl(-1, -1, parameter.symbol)
                                    }

                                    arguments[0] = IrGetValueImpl(-1, -1, mixinFunction.parameters.first { it.kind == IrParameterKind.DispatchReceiver }.symbol)
                                },
                            )*/
                        }
                    }
                },
            )
        }
    }

    fun transform(moduleFragment: IrModuleFragment, pluginContext: IrPluginContext, irLookup: MutableMap<IrType, IrType>) {
        moduleFragment.transformChildren(MixinFieldAccessTransform(), null)
        moduleFragment.transformChildren(MixinFieldTransform(irLookup, pluginContext), MixinFieldTransform.MixinFieldData())
        moduleFragment.transformChildren(IrMixinFieldInvokerTransformer(irLookup, pluginContext), emptyList())
    }
}
