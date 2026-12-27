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
import org.jetbrains.kotlin.ir.declarations.IrModuleFragment
import org.jetbrains.kotlin.ir.declarations.IrProperty
import org.jetbrains.kotlin.ir.declarations.createExpressionBody
import org.jetbrains.kotlin.ir.declarations.impl.IrFileImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrAnnotationImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrClassReferenceImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrConstImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrConstructorCallImpl
import org.jetbrains.kotlin.ir.expressions.impl.IrThrowImpl
import org.jetbrains.kotlin.ir.expressions.impl.fromSymbolOwner
import org.jetbrains.kotlin.ir.extensionReceiverClass
import org.jetbrains.kotlin.ir.extensionReceiverType
import org.jetbrains.kotlin.ir.symbols.IrPropertySymbol
import org.jetbrains.kotlin.ir.symbols.IrSimpleFunctionSymbol
import org.jetbrains.kotlin.ir.symbols.impl.IrPropertySymbolImpl
import org.jetbrains.kotlin.ir.types.IrType
import org.jetbrains.kotlin.ir.types.classOrFail
import org.jetbrains.kotlin.ir.types.defaultType
import org.jetbrains.kotlin.ir.types.typeWith
import org.jetbrains.kotlin.ir.util.NaiveSourceBasedFileEntryImpl
import org.jetbrains.kotlin.ir.util.addChild
import org.jetbrains.kotlin.ir.util.addFile
import org.jetbrains.kotlin.ir.util.constructors
import org.jetbrains.kotlin.ir.util.createThisReceiverParameter
import org.jetbrains.kotlin.ir.util.defaultType
import org.jetbrains.kotlin.ir.util.hasAnnotation
import org.jetbrains.kotlin.ir.util.kotlinFqName
import org.jetbrains.kotlin.ir.visitors.IrElementTransformerVoid
import org.jetbrains.kotlin.ir.visitors.transformChildrenVoid
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.Name
import kotlin.collections.plus

val registerInjectedPropertiesExtensions: KittinModuleProcessor = { moduleFragment, pluginContext, config ->
    val collection: InjectedPropertiesCollection = mutableMapOf()
    moduleFragment.transformChildrenVoid(InjectedPropertyCollector(collection, pluginContext))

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
    val accessor = IrFileImpl(
        NaiveSourceBasedFileEntryImpl("/$name"),
        FirPackageFragmentDescriptor(generatedPackage + "injected_properties", moduleFragment.descriptor),
        moduleFragment
    )
    val mixin = IrFileImpl(
        NaiveSourceBasedFileEntryImpl("/$name-mixin"),
        FirPackageFragmentDescriptor(mixinPackage + "injected_properties", moduleFragment.descriptor),
        moduleFragment
    )
    mixin.attributeOwnerId = mixin
    accessor.attributeOwnerId = accessor


    val mixinFinder = pluginContext.finderForSource(mixin)
    val accessorFinder = pluginContext.finderForSource(accessor)

    val accessorClass = pluginContext.irFactory.buildClass {
        visibility = DescriptorVisibilities.PUBLIC
        this.name = name
        this.modality = Modality.ABSTRACT
        kind = ClassKind.INTERFACE
        this.origin = KittinMixinGenerated
    }.apply {
        createThisReceiverParameter()
    }


    val mixinClass = pluginContext.irFactory.buildClass {
        visibility = DescriptorVisibilities.PUBLIC
        this.name = name
        kind = ClassKind.CLASS
        this.origin = KittinMixinGenerated
    }.apply {
        createThisReceiverParameter()
    }

    collection.forEach { [symbol, property] ->
        val originalProperty = symbol.owner
        mixin.recordLookupUsage(originalProperty)
        accessor.recordLookupUsage(originalProperty)

        val function = pluginContext.irFactory.addFunction(accessorClass) {
            this.name = Name.identifier("$modId-${originalProperty.name}-getter")
            this.modality = Modality.ABSTRACT
            this.visibility = DescriptorVisibilities.PUBLIC
            this.origin = KittinMixinGenerated
            this.returnType = originalProperty.getter!!.returnType
        }

    }

    accessor.addChild(accessorClass)
    mixin.addChild(mixinClass)
    moduleFragment.addFile(mixin)
    moduleFragment.addFile(accessor)

}