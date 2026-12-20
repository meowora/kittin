package cat.mona.kittin.compiler.ir

import cat.mona.kittin.compiler.KittinConstants
import cat.mona.kittin.compiler.KittinConstants.accessorAnnotation
import cat.mona.kittin.compiler.KittinConstants.accessorFieldName
import cat.mona.kittin.compiler.KittinConstants.accessorRemapped
import cat.mona.kittin.compiler.KittinConstants.accessorType
import cat.mona.kittin.compiler.KittinConstants.invokerAnnotation
import cat.mona.kittin.compiler.KittinConstants.kittinAccessor
import cat.mona.kittin.compiler.KittinConstants.not
import cat.mona.kittin.compiler.KittinConstants.plus
import cat.mona.kittin.compiler.KittinGenerated
import cat.mona.kittin.compiler.KittinMixinGenerated
import cat.mona.kittin.compiler.utils.without
import cat.mona.kittin.compiler.utils.withoutDispatch
import cat.mona.kittin.compiler.utils.withoutExtension
import org.jetbrains.kotlin.backend.common.extensions.IrPluginContext
import org.jetbrains.kotlin.cli.common.messages.CompilerMessageSeverity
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
import org.jetbrains.kotlin.ir.declarations.IrAnnotationContainer
import org.jetbrains.kotlin.ir.declarations.IrDeclarationWithName
import org.jetbrains.kotlin.ir.declarations.IrFile
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrMutableAnnotationContainer
import org.jetbrains.kotlin.ir.declarations.IrParameterKind
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.IrValueParameter
import org.jetbrains.kotlin.ir.declarations.createExpressionBody
import org.jetbrains.kotlin.ir.declarations.impl.IrFileImpl
import org.jetbrains.kotlin.ir.expressions.IrConst
import org.jetbrains.kotlin.ir.expressions.IrTypeOperator
import org.jetbrains.kotlin.ir.expressions.impl.IrCallImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrClassReferenceImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrConstImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrConstructorCallImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrGetValueImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrTypeOperatorCallImpl
import org.jetbrains.kotlin.ir.expressions.impl.fromSymbolOwner
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classFqName
import org.jetbrains.kotlin.ir.types.classOrFail
import org.jetbrains.kotlin.ir.types.getClass
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.ir.util.NaiveSourceBasedFileEntryImpl
import org.jetbrains.kotlin.ir.util.addChild
import org.jetbrains.kotlin.ir.util.addFile
import org.jetbrains.kotlin.ir.util.constructors
import org.jetbrains.kotlin.ir.util.createThisReceiverParameter
import org.jetbrains.kotlin.ir.util.defaultType
import org.jetbrains.kotlin.ir.util.dump
import org.jetbrains.kotlin.ir.util.functions
import org.jetbrains.kotlin.ir.util.getAnnotation
import org.jetbrains.kotlin.ir.util.getArgumentsWithIr
import org.jetbrains.kotlin.ir.util.hasAnnotation
import org.jetbrains.kotlin.ir.visitors.IrElementTransformerVoid
import org.jetbrains.kotlin.ir.visitors.transformChildrenVoid
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.Name
import kotlin.collections.minus


enum class AccessorType(val annotation: ClassId) {
    SETTER(accessorAnnotation),
    GETTER(accessorAnnotation),
    INVOKER(invokerAnnotation),
}

data class IrValueParameterWrapper(val parameter: IrValueParameter) {
    val type = parameter.type


    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is IrValueParameterWrapper) return false

        if (type != other.type) return false

        return true
    }

    override fun hashCode(): Int {
        return type.hashCode()
    }
}

data class AccessorMetadata(val name: String, val remap: Boolean, val returnType: IrType, val parameters: Array<IrValueParameterWrapper>, val type: AccessorType) {
    companion object {
        fun of(name: String, remap: Boolean, returnType: IrType, parameters: List<IrValueParameter>, type: AccessorType) = AccessorMetadata(name, remap, returnType, parameters.map(::IrValueParameterWrapper).toTypedArray(), type)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AccessorMetadata) return false

        if (remap != other.remap) return false
        if (name != other.name) return false
        if (returnType != other.returnType) return false
        if (!parameters.contentEquals(other.parameters)) return false
        if (type != other.type) return false

        return true
    }

    override fun hashCode(): Int {
        var result = remap.hashCode()
        result = 31 * result + name.hashCode()
        result = 31 * result + returnType.hashCode()
        result = 31 * result + parameters.contentHashCode()
        result = 31 * result + type.hashCode()
        return result
    }
}
typealias AccessorCollector = MutableMap<IrType?, MutableSet<AccessorMetadata>>

class AccessorTransformer(val pluginContext: IrPluginContext, val typeLookup: Map<IrType, IrType>) : IrElementTransformerVoid() {

    private fun IrAnnotationContainer.isAccessorOrInvoker() = this.hasAnnotation(kittinAccessor) || this.hasAnnotation(invokerAnnotation)

    override fun visitSimpleFunction(declaration: IrSimpleFunction): IrStatement {
        if (!declaration.isAccessorOrInvoker() || declaration.origin == KittinMixinGenerated) {
            return super.visitSimpleFunction(declaration)
        }

        val receiver = declaration.parameters.firstOrNull { it.kind == IrParameterKind.ExtensionReceiver } ?: run {

            declaration.let {
                pluginContext.messageCollector.report(CompilerMessageSeverity.STRONG_WARNING, it.dump())
            }
            return super.visitSimpleFunction(declaration)
        }

        val factory = pluginContext.irFactory

        val type = typeLookup[receiver.type]!!
        val irClass = type.getClass()!!
        val casted = IrTypeOperatorCallImpl(
            -1, -1, type, IrTypeOperator.CAST, type,
            IrGetValueImpl(-1, -1, receiver.symbol)
        )

        val kind =  declaration.accessorType(pluginContext)

        val parameters = declaration.parameters.withoutExtension().withoutDispatch()

        val function = irClass.functions.find {
            it.accessorType == kind &&
                it.accessorFieldName == declaration.getAccessorName()
                && it.accessorRemapped == declaration.isRemapped()
                && it.parameters.withoutDispatch().map { it.type }.toTypedArray().contentEquals(parameters.map { it.type }.toTypedArray())
        }!!

        declaration.body = factory.createExpressionBody(
            IrCallImpl(
                -1,
                -1,
                function.returnType,
                function.symbol,
            ).apply {
                for ((index, parameter) in parameters.withIndex()) {
                    arguments[1 + index] = IrGetValueImpl(-1, -1, parameter.symbol)
                }

                arguments[0] = casted
            },
        )

        declaration.annotations -= declaration.annotations.filter { it.type.classFqName == kind.annotation.asSingleFqName() }

        declaration.isExternal = false

        return super.visitSimpleFunction(declaration)
    }

}


fun <T> T.accessorOrInvoker() where T : IrMutableAnnotationContainer, T : IrDeclarationWithName = getAnnotation(!kittinAccessor) ?: getAnnotation(!invokerAnnotation)

fun <T> T.getAccessorName(): String where T : IrMutableAnnotationContainer, T : IrDeclarationWithName {
    return (accessorOrInvoker()?.getArgumentsWithIr()?.find { (key) ->
        key.name.asString() == "value"
    }?.second as IrConst?)?.value?.toString() ?: this.name.asString()
}

fun <T> T.isRemapped(): Boolean where T : IrMutableAnnotationContainer, T : IrDeclarationWithName {
    return ((accessorOrInvoker()?.getArgumentsWithIr()?.find { (key) ->
        key.name.asString() == "remap"
    }?.second as IrConst?)?.value as Boolean?) ?: true
}

fun IrSimpleFunction.accessorType(pluginContext: IrPluginContext): AccessorType {
    return if (hasAnnotation(kittinAccessor)) {
        if (returnType == pluginContext.irBuiltIns.unitType) {
            AccessorType.SETTER
        } else {
            AccessorType.GETTER
        }
    } else AccessorType.INVOKER
}

class AccessorVisitor(val collector: KittinGenerationContext, val pluginContext: IrPluginContext) : IrElementTransformerVoid() {

    private fun IrAnnotationContainer.isAccessorOrInvoker() = this.hasAnnotation(kittinAccessor) || this.hasAnnotation(invokerAnnotation)

    override fun visitSimpleFunction(declaration: IrSimpleFunction): IrStatement {
        if (!declaration.isAccessorOrInvoker()) return super.visitSimpleFunction(declaration)

        val classId = declaration.parameters.find { it.kind == IrParameterKind.ExtensionReceiver }!!.type

        val name = declaration.getAccessorName()
        val remap = declaration.isRemapped()

        collector.accessors.register(
            classId,
            AccessorMetadata.of(
                name,
                remap,
                declaration.returnType,
                declaration.parameters.filterNot { it.kind == IrParameterKind.DispatchReceiver },
                declaration.accessorType(pluginContext),
            ),
        )

        return super.visitSimpleFunction(declaration)
    }

}

object AccessorGenerator {

    fun collect(accessors: KittinGenerationContext, moduleFragment: IrModuleFragment, pluginContext: IrPluginContext) {
        moduleFragment.transformChildrenVoid(AccessorVisitor(accessors, pluginContext))
    }

    fun createAccessorFiles(
        pluginContext: IrPluginContext,
        context: KittinGenerationContext,
        mixinPackage: FqName,
        moduleFragment: IrModuleFragment,
        irLookup: MutableMap<IrType, IrType>,
        modId: String,
    ) : MixinProvider {
        val results = KittinResult()

        val irBuiltIns = pluginContext.irBuiltIns
        context.accessors.forEach { (type, accessors) ->
            val name = !(type!!.classFqName!!.shortNameOrSpecial().asString() + "Accessor")
            results.add("accessors." + name.asString())

            moduleFragment.addFile(
                IrFileImpl(
                    fileEntry = NaiveSourceBasedFileEntryImpl(name = name.asString()),
                    packageFragmentDescriptor = FirPackageFragmentDescriptor(mixinPackage + "accessors", moduleFragment.descriptor),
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
                    irLookup[type] = accessor.defaultType

                    val classType = pluginContext.referenceClass(KittinConstants.mixinAnnotation)!!
                    accessor.annotations += IrConstructorCallImpl.fromSymbolOwner(classType.typeWith(), classType.constructors.single()).apply {
                        arguments[0] = IrClassReferenceImpl(-1, -1, type, type.classOrFail, type)
                    }

                    accessors.forEach { (name, remap, returnType, parameters, type) ->
                        val accessorFunction = pluginContext.irFactory.addFunction(accessor) {
                            this.name = Name.identifier($$"$$modId$$$name$${if (remap) $$"$remapped" else ""}$$${type.name.lowercase()}")
                            this.returnType = returnType
                            this.modality = Modality.ABSTRACT
                            this.visibility = DescriptorVisibilities.PUBLIC
                            this.origin = KittinMixinGenerated
                        }

                        accessorFunction.parameters += accessorFunction.buildReceiverParameter {
                            this.type = accessor.typeWith()
                            this.origin = KittinMixinGenerated
                        }

                        val classType = pluginContext.referenceClass(type.annotation)!!
                        accessorFunction.annotations += IrConstructorCallImpl.fromSymbolOwner(classType.typeWith(), classType.constructors.single()).apply {
                            arguments[0] = IrConstImpl.string(UNDEFINED_OFFSET, UNDEFINED_OFFSET, irBuiltIns.stringType, name)
                            arguments[1] = IrConstImpl.boolean(UNDEFINED_OFFSET, UNDEFINED_OFFSET, irBuiltIns.booleanType, remap)
                        }

                        accessorFunction.accessorType = type
                        accessorFunction.accessorFieldName = name
                        accessorFunction.accessorRemapped = remap

                        for ((parameter) in parameters) {
                            if (parameter.kind == IrParameterKind.ExtensionReceiver) continue
                            accessorFunction.addValueParameter {
                                this.name = parameter.name
                                this.updateFrom(parameter)
                                this.origin = KittinMixinGenerated
                            }
                        }
                    }

                    addChild(accessor)
                },
            )
        }

        return results
    }

    fun transform(moduleFragment: IrModuleFragment, pluginContext: IrPluginContext, irLookup: MutableMap<IrType, IrType>) {
        moduleFragment.transformChildrenVoid(AccessorTransformer(pluginContext, irLookup))
    }

}
