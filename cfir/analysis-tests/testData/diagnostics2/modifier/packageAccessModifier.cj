// FILE: publicPackageDecl.cj
public package pkgmodpublic

public class PublicPkgMarked {
}

// FILE: publicPackageUse.cj
public package pkgmodpublic

func usePublicPkgMarked(): PublicPkgMarked {
    return PublicPkgMarked()
}

// FILE: protectedPackageDecl.cj
protected package pkgmodprotected

protected class ProtectedPkgMarked {
}

// FILE: protectedPackageUse.cj
protected package pkgmodprotected

func useProtectedPkgMarked(): ProtectedPkgMarked {
    return ProtectedPkgMarked()
}

// FILE: internalPackageDecl.cj
internal package pkgmodinternal

internal class InternalPkgMarked {
}

// FILE: internalPackageUse.cj
internal package pkgmodinternal

func useInternalPkgMarked(): InternalPkgMarked {
    return InternalPkgMarked()
}
