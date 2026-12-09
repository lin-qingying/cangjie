# CJMP common CJO source fixture

`common.cj` records the source package identity for the CJO fixture consumed by
the CLI tests. Its base64 test resource is stored under
`chir/chir-tree/testResources/cjmpRawCommon/`.

The compiler's v1.1.3 CHIR binary used a schema no longer consumed by this
project, so it is not kept as a `.chir` fixture. Current positional CHIR tests
encode their common package with the Stdx schema.
