# Kittins
A kotlin compiler plugin that allows you to write mixins in a kotlin native way.

<div align="center">

![Maven release](https://img.shields.io/maven-metadata/v?metadataUrl=https%3A%2F%2Fmaven.mona.cat%2Freleases%2Fcat%2Fmona%2Fkittin-bridge%2Fmaven-metadata.xml&label=Release&labelColor=%23c6d0f5&color=%23a6d189)
![Maven snapshot](https://img.shields.io/maven-metadata/v?metadataUrl=https%3A%2F%2Fmaven.mona.cat%2Fsnapshots%2Fcat%2Fmona%2Fkittin-bridge%2Fmaven-metadata.xml&label=Snapshot&labelColor=%23c6d0f5&color=%23ca9ee6)
    
</div>

## Supported Features

### Invokers/Accessors

Invokers and accessors for private methods/fields are very intuitive.
For example:

```java
class Player {
    ...
    private boolean doSomething() { 
        return ...
    }
    ...
}
```

An invoker for that method can be written as
```kt
@Invoker //make sure it's the kittin invoker
external fun Player.doSomething(): Boolean
```

A very similar concept is true for accessors

```java
class Player {
    ...
    private final boolean someField;
    ...
}
```
The accessor would look something like this
```kt
@Accessor //make sure it's the kittin invoker
external val Player.someField: Boolean
```
And in case you want a mutable accessor
```kt
@Accessor // make sure it's the kittin invoker
@Final // only needed if field you want to access is final
external var Player.someField: Boolean
```

### Injected Properties
Injected properties allow you to add fields into instances.

These properties should support most of kotlins property features, namely the following:
- Lateinit
- Delegates

Sadly due to how kotlin works you can't use custom get/set methods right now.

```kt
@InjectedProperty
external lateinit var Player.rank: Rank

@InjectedProperty
external val Player.somethingLazy: Something by kittinLazy {
    this.stringUuid
}
```

## Using the library

The compiler plugin is fully configured through the kittin gradle plugin.
To add it to a project just add the following

to your `settings.gradle.kts`
```kts
pluginManagement {
    repositories {
        ...
        maven("https://maven.mona.cat/plugins/") // this is for both stable and beta versions
    }
}
```

to your `build.gradle.kts`

```kts
plugins {
  ...
  id("cat.mona.kittin") version "<version>"
}
```

where version is made derived from the plugin version + the kotlin version your project uses in the format `version+kotlin`.
So For example version `1.0.0` on kotlin `2.5.0` would be `1.0.0+2.5.0`

### Configuring the plugin

```kt
kittin {
    modId = "your mod id" // required
    modPackage = "your mod package" // required
    required // whether the mixin file is required
    minVersion // The minimum mixin version 
    compatibilityLevel // The compatibility version of the mixin system
    mixinPlugin // The mixin plugin to use for the generated config.
    mixinExtrasVersion // The minimum mixin extras version to use.
    injectorsRequired // The amount of required injectors
    
    compilations.create("main") {
        // overrides for the "main" compilation
    }
}

```
