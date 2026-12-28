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
import org.jetbrains.kotlin.ir.IrElement
import org.jetbrains.kotlin.ir.IrStatement
import org.jetbrains.kotlin.ir.UNDEFINED_OFFSET
import org.jetbrains.kotlin.ir.builders.declarations.addConstructor
import org.jetbrains.kotlin.ir.builders.declarations.addGetter
import org.jetbrains.kotlin.ir.builders.declarations.addSetter
import org.jetbrains.kotlin.ir.builders.declarations.addValueParameter
import org.jetbrains.kotlin.ir.builders.declarations.buildClass
import org.jetbrains.kotlin.ir.builders.declarations.buildField
import org.jetbrains.kotlin.ir.builders.declarations.buildProperty
import org.jetbrains.kotlin.ir.builders.declarations.buildReceiverParameter
import org.jetbrains.kotlin.ir.declarations.IrFunction
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrParameterKind
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.IrSimpleFunction
import org.jetbrains.kotlin.ir.declarations.createExpressionBody
import org.jetbrains.kotlin.ir.declarations.impl.IrFileImpl
import org.jetbrains.kotlin.ir.expressions.IrBody
import org.jetbrains.kotlin.ir.expressions.IrCall
import org.jetbrains.kotlin.ir.expressions.IrExpression
import org.jetbrains.kotlin.ir.expressions.IrFieldAccessExpression
import org.jetbrains.kotlin.ir.expressions.IrGetField
import org.jetbrains.kotlin.ir.expressions.IrGetValue
import org.jetbrains.kotlin.ir.expressions.IrReturn
import org.jetbrains.kotlin.ir.expressions.IrSetField
import org.jetbrains.kotlin.ir.expressions.IrTypeOperator
import org.jetbrains.kotlin.ir.expressions.IrValueAccessExpression
import org.jetbrains.kotlin.ir.expressions.impl.IrAnnotationImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrCallImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrClassReferenceImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrDelegatingConstructorCallImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrGetFieldImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrGetValueImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrSetFieldImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrTypeOperatorCallImpl
import org.jetbrains.kotlin.ir.expressions.impl.fromSymbolOwner
import org.jetbrains.kotlin.ir.symbols.IrFieldSymbol
import org.jetbrains.kotlin.ir.symbols.IrFunctionSymbol
import org.jetbrains.kotlin.ir.symbols.IrPropertySymbol
import org.jetbrains.kotlin.ir.symbols.IrSimpleFunctionSymbol
import org.jetbrains.kotlin.ir.symbols.IrValueSymbol
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classOrFail
import org.jetbrains.kotlin.ir.types.defaultType
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.ir.util.NaiveSourceBasedFileEntryImpl
import org.jetbrains.kotlin.ir.util.addChild
import org.jetbrains.kotlin.ir.util.addFile
import org.jetbrains.kotlin.ir.util.constructors
import org.jetbrains.kotlin.ir.util.createThisReceiverParameter
import org.jetbrains.kotlin.ir.util.deepCopyWithSymbols
import org.jetbrains.kotlin.ir.util.defaultType
import org.jetbrains.kotlin.ir.util.hasAnnotation
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.visitors.IrElementTransformerVoid
import org.jetbrains.kotlin.ir.visitors.transformChildrenVoid
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.name.SpecialNames

val registerInjectedPropertiesExtensions: KittinModuleProcessor = { moduleFragment, pluginContext, config ->
    val collection: InjectedPropertiesCollection = mutableMapOf()
    moduleFragment.transformChildrenVoid(InjectedPropertyCollector(collection, pluginContext))
    createInjectedPropertyFiles(
        config.mixinPackage,
        config.generatedPackage,
        collection,
        pluginContext,
        moduleFragment,
        config.modId,
    ) {
        println(it)
    }
}

typealias InjectedPropertiesCollection = MutableMap<IrType, MutableMap<IrPropertySymbol, InjectedProperty>>

data class InjectedProperty(
    var getter: IrSimpleFunctionSymbol? = null,
    var setter: IrSimpleFunctionSymbol? = null,
)

class InjectedPropertyCollector(
    val collection: InjectedPropertiesCollection,
    val pluginContext: IrPluginContext,
) : IrElementTransformerVoid() {
    override fun visitProperty(declaration: IrProperty): IrStatement = declaration.apply {
        if (!this.hasAnnotation(Names.InjectedProperty)) return@apply

        collection.computeIfAbsent(
            declaration.getter?.let { it.parameters.extensionReceiver?.type ?: it.companionExtensionClass?.defaultType } ?: return@apply
        ) {
            mutableMapOf()
        }[declaration.symbol] = InjectedProperty()
    }
}

context(configuration: CompilerConfiguration)
fun createInjectedPropertyFiles(
    mixinPackage: FqName,
    generatedPackage: FqName,
    collection: InjectedPropertiesCollection,
    pluginContext: IrPluginContext,
    moduleFragment: IrModuleFragment,
    modId: String,
    callback: (FqName) -> Unit,
) {
    collection.forEach { [type, targets] ->
        createInjectedPropertyFile(
            mixinPackage,
            generatedPackage,
            type, targets,
            pluginContext,
            moduleFragment,
            modId,
            callback,
        )
    }
}

context(configuration: CompilerConfiguration)
fun createInjectedPropertyFile(
    mixinPackage: FqName,
    generatedPackage: FqName,
    target: IrType,
    collection: MutableMap<IrPropertySymbol, InjectedProperty>,
    pluginContext: IrPluginContext,
    moduleFragment: IrModuleFragment,
    modId: String,
    callback: (FqName) -> Unit,
) {
    val targetOwner = target.classOrFail.owner
    val name = Name.identifier(targetOwner.kotlinFqName.toString().replace(".", "_") + "InjectedPropertyAccessor")
    val accessorFile = IrFileImpl(
        NaiveSourceBasedFileEntryImpl("/$name", lineStartOffsets = Array(20) { it }.toIntArray(), 20, 0),
        FirPackageFragmentDescriptor(generatedPackage + "injected_properties", moduleFragment.descriptor),
        moduleFragment
    )
    val mixinFile = IrFileImpl(
        NaiveSourceBasedFileEntryImpl("/$name-mixin", lineStartOffsets = Array(20) { it }.toIntArray(), 20, 0),
        FirPackageFragmentDescriptor(mixinPackage + "injected_properties", moduleFragment.descriptor),
        moduleFragment
    )
    mixinFile.attributeOwnerId = mixinFile
    accessorFile.attributeOwnerId = accessorFile


    val mixinFinder = pluginContext.finderForSource(mixinFile)
    val accessorFinder = pluginContext.finderForSource(accessorFile)

    val accessorClass = pluginContext.irFactory.buildClass {
        visibility = DescriptorVisibilities.PUBLIC
        this.name = name
        this.modality = Modality.ABSTRACT
        kind = ClassKind.INTERFACE
        this.origin = KittinMixinGenerated
    }.apply {
        parent = accessorFile
        markPendingKotlinMetadataRemoval(accessorFinder)
        createThisReceiverParameter()
    }


    val mixinClass = pluginContext.irFactory.buildClass {
        visibility = DescriptorVisibilities.PUBLIC
        this.name = name
        kind = ClassKind.CLASS
        this.origin = KittinMixinGenerated
    }.apply {
        parent = mixinFile
        markPendingKotlinMetadataRemoval(mixinFinder)
        createThisReceiverParameter()
    }


    val mixinSymbol = mixinFinder.findClass(Names.mixinAnnotation.classId)!!
    mixinClass.annotations += IrAnnotationImpl.fromSymbolOwner(
        mixinSymbol.typeWith(),
        mixinSymbol.constructors.single()
    ).apply {
        arguments[0] = IrClassReferenceImpl(-1, -1, type, targetOwner.symbol, target.type).wrapInVararg(pluginContext)
    }

    // for the love of all that's holy, don't change the offsets, they are needed for the property default value to work correctly
    mixinClass.superTypes = listOf(accessorClass.defaultType)
    val body = pluginContext.irFactory.createBlockBody(0, 0)
    val constructor = mixinClass.addConstructor {
        startOffset = 0
        endOffset = 0
        this.name = SpecialNames.INIT
    }
    constructor.body = body

    body.statements.add(IrDelegatingConstructorCallImpl(0, 0, pluginContext.irBuiltIns.unitType, pluginContext.irBuiltIns.anyClass.constructors.single(), 0))

    collection.forEach { [symbol, property] ->
        val originalProperty = symbol.owner
        mixinFile.recordLookupUsage(originalProperty)
        accessorFile.recordLookupUsage(originalProperty)
        val originalSetter = originalProperty.setter
        val originalGetter = originalProperty.getter!!
        val originalBackingField = originalProperty.backingField!!

        val accessorProperty = pluginContext.irFactory.buildProperty {
            updateFrom(originalProperty)
            this.name = Name.identifier("$modId-{kittin}-${originalProperty.name}")
            modality = Modality.ABSTRACT
            isLateinit = false
        }

        accessorClass.addChild(accessorProperty)

        val accessorGetter = accessorProperty.addGetter {
            returnType = originalProperty.getter!!.returnType
            modality = Modality.ABSTRACT
        }
        accessorGetter.parameters += accessorGetter.buildReceiverParameter {
            type = accessorClass.defaultType
            origin = KittinMixinGenerated
        }
        val accessorSetter = originalSetter?.let { originalSetter ->
            accessorProperty.addSetter {
                modality = Modality.ABSTRACT
                returnType = pluginContext.irBuiltIns.unitType
            }.also {
                it.parameters += it.buildReceiverParameter {
                    type = accessorClass.defaultType
                    origin = KittinMixinGenerated
                }
                it.addValueParameter {
                    this.name = Name.identifier("value")
                    this.type = originalSetter.returnType
                }
            }
        }

        val mixinProperty = pluginContext.irFactory.buildProperty {
            updateFrom(originalProperty)
            this.name = Name.identifier("$modId-{kittin}-${originalProperty.name}")
            modality = Modality.ABSTRACT
        }
        mixinClass.addChild(mixinProperty)

        val backingField = pluginContext.irFactory.buildField {
            updateFrom(originalBackingField)
            this.isStatic = false
            origin = KittinMixinGenerated
            this.name = Name.identifier("$modId-{kittin}-${originalProperty.name}-field")
        }
        backingField.parent = mixinClass
        mixinProperty.backingField = backingField

        originalBackingField.initializer?.let { initializer ->
            body.statements.add(
                IrSetFieldImpl(
                    3,
                    3,
                    backingField.symbol,
                    IrGetValueImpl(3, 3, mixinClass.thisReceiver!!.symbol),
                    initializer.expression.deepCopyWithSymbols(accessorClass).apply {
                        attributeOwnerId = this
                        startOffset = 3
                        endOffset = 3
                        this.transformChildrenVoid(object : IrElementTransformerVoid() {
                            override fun visitElement(element: IrElement): IrElement {
                                element.attributeOwnerId = element.attributeOwnerId
                                element.startOffset = 3
                                element.endOffset = 3
                                return super.visitElement(element)
                            }
                        })
                    },
                    pluginContext.irBuiltIns.unitType
                )
            )
        }

        val mixinGetter = mixinProperty.addGetter {
            this.updateFrom(accessorGetter)
            this.name = accessorGetter.name
            this.returnType = originalGetter.returnType
            this.modality = Modality.FINAL
        }.also {
            it.parameters += it.buildReceiverParameter {
                type = mixinClass.defaultType
                origin = KittinMixinGenerated
            }
            it.overriddenSymbols = listOf(accessorGetter.symbol)
        }
        val mixinSetter = accessorSetter?.let { accessorSetter ->
            mixinProperty.addSetter {
                this.updateFrom(accessorSetter)
                this.returnType = pluginContext.irBuiltIns.unitType
                this.name = accessorSetter.name
                this.modality = Modality.FINAL
            }.also {
                it.parameters += it.buildReceiverParameter {
                    type = mixinClass.defaultType
                    origin = KittinMixinGenerated
                }
                it.addValueParameter {
                    this.name = Name.identifier("value")
                    this.type = backingField.type
                }
                it.overriddenSymbols = listOf(accessorSetter.symbol)
            }
        }

        mixinGetter.body = originalGetter.body!!.replaceFieldSymbol(originalBackingField.symbol, backingField.symbol)
            .replaceValueSymbol(originalGetter.parameters.extensionReceiver!!.symbol, mixinGetter.dispatchReceiverParameter!!.symbol)
            .replaceFunctionSymbol(originalGetter.symbol, mixinGetter.symbol)
            .replaceFunctionSymbol(originalSetter?.symbol, mixinSetter?.symbol)

        mixinSetter?.let {
            val singleParameter = it.parameters.single { it.kind == IrParameterKind.Regular }
            it.body = originalSetter.body!!.replaceFieldSymbol(originalBackingField.symbol, backingField.symbol)
                .replaceValueSymbol(originalSetter.parameters.extensionReceiver!!.symbol, mixinSetter.dispatchReceiverParameter!!.symbol)
                .replaceValueSymbol(originalSetter.parameters.single { it.kind == IrParameterKind.Regular }.symbol, singleParameter.symbol)
                .replaceFunctionSymbol(originalSetter.symbol, mixinSetter.symbol)
                .replaceFunctionSymbol(originalGetter.symbol, mixinGetter.symbol)
        }

        originalProperty.backingField = null
        originalGetter.isExternal = false
        originalProperty.isLateinit = false
        originalGetter.body = pluginContext.irFactory.createExpressionBody(
            IrCallImpl(
                UNDEFINED_OFFSET, UNDEFINED_OFFSET,
                accessorGetter.returnType,
                accessorGetter.symbol,
            ).apply {
                this.dispatchReceiver = IrTypeOperatorCallImpl(
                    -1,
                    -1,
                    accessorGetter.dispatchReceiverParameter?.type!!,
                    IrTypeOperator.CAST,
                    accessorGetter.dispatchReceiverParameter?.type!!,
                    IrGetValueImpl(-1, -1, originalGetter.parameters.extensionReceiver!!.symbol)
                )
            }
        )

        originalProperty.setter?.let {
            it.isExternal = false
            it.body = pluginContext.irFactory.createExpressionBody(
                IrCallImpl(
                    UNDEFINED_OFFSET, UNDEFINED_OFFSET,
                    accessorSetter!!.returnType,
                    accessorSetter.symbol,
                ).apply {
                    this.dispatchReceiver = IrTypeOperatorCallImpl(
                        -1,
                        -1,
                        accessorSetter.dispatchReceiverParameter?.type!!,
                        IrTypeOperator.CAST,
                        accessorSetter.dispatchReceiverParameter?.type!!,
                        IrGetValueImpl(-1, -1, it.parameters.extensionReceiver!!.symbol)
                    )
                    val parameter = it.parameters.single { it.kind == IrParameterKind.Regular }
                    arguments[1] = IrGetValueImpl(UNDEFINED_OFFSET, UNDEFINED_OFFSET, parameter.type, parameter.symbol)
                }
            )

        }
    }

    accessorFile.addChild(accessorClass)
    mixinFile.addChild(mixinClass)
    moduleFragment.addFile(accessorFile)
    moduleFragment.addFile(mixinFile)
}

fun IrBody.replaceFieldSymbol(original: IrFieldSymbol, other: IrFieldSymbol) : IrBody {
    this.transformChildrenVoid(object : IrElementTransformerVoid() {
        override fun visitFieldAccess(expression: IrFieldAccessExpression): IrExpression {
            if (expression.symbol == original) {
                expression.symbol = other
            }
            return super.visitFieldAccess(expression)
        }
    })
    return this
}
fun IrBody.replaceValueSymbol(original: IrValueSymbol, other: IrValueSymbol) : IrBody {
    this.transformChildrenVoid(object : IrElementTransformerVoid() {
        override fun visitValueAccess(expression: IrValueAccessExpression): IrExpression {
            if (expression.symbol == original) {
                expression.symbol = other
            }
            return super.visitValueAccess(expression)
        }
    })
    return this
}
fun IrBody.replaceFunctionSymbol(original: IrSimpleFunctionSymbol?, other: IrSimpleFunctionSymbol?) : IrBody {
    original ?: return this
    other ?: return this
    this.transformChildrenVoid(object : IrElementTransformerVoid() {
        override fun visitReturn(expression: IrReturn): IrExpression {
            if (expression.returnTargetSymbol == original) {
                expression.returnTargetSymbol = other
            }
            return super.visitReturn(expression)
        }
        override fun visitCall(expression: IrCall): IrExpression {
            if (expression.symbol == original) {
                expression.symbol = other
            }
            return super.visitCall(expression)
        }
    })
    return this
}