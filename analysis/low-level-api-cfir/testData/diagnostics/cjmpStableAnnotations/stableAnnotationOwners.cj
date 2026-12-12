// LANGUAGE_VERSION: 1.2.1
// MODULE: common
// CJMP_MODE: COMMON
// MAIN_MODULE
// FILE: stableAnnotationOwners.cj
package cjmp_stable_annotation_owners

@EnsurePreparedToMock
public func ordinary(): Int64 { 1 }

@EnsurePreparedToMock
public common func denied(): Int64 { 1 }

@CallingConv[C]
public common func wrongConvention(): Int64 { 1 }
