# CHIR -> JVM Backend Contract

## Input

- `ChirJvmCodegenInput.chirPackage`: CHIR package model (`:chir:chir-tree`) as the backend source.
- `ChirJvmCodegenInput.options`: JVM classfile and output behavior.

Instance methods and constructors use the official CHIR ABI: the first parameter is the receiver. JVM lowering binds that parameter to local slot 0 and excludes it from the method descriptor. Static and extend functions keep their full parameter list in the descriptor.

`MethodSignatureMapper` registers the complete declaration graph before generating bodies. Method declarations, direct and virtual calls, and method handles share the same semantic identity, declaring owner, and signature. Class references retain their nominal JVM carrier.

Abstract functions carry the official `abstract` attribute and have no CFG. Their attribute survives CHIR serialization and official import. Static abstract Cangjie methods require a lowering phase before JVM method generation. A local constructor used as a factory method handle has a callable type containing its ordinary parameters and returning the constructed owner; the initializer declaration retains its receiver and Unit return type.

## Output

- `ChirJvmCodegenOutput.classes`: JVM `.class` artifacts with stable relative paths.
- `JvmArtifactWriter`: writes generated classes to a directory or a standard JVM `.jar`.

## Safety Contract

- CHIR validation runs before lowering unless explicitly disabled.
- Unsupported CHIR types, expressions, terminators, or ABI cases fail fast through `JvmCodegenException`.
- Generated classes must be loadable by the JVM verifier; tests should load the bytes or inspect them through ASM.
