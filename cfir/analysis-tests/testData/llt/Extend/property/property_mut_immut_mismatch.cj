


interface I {
    mut static prop p1: Int64
    mut prop p2: Int64
    static prop p3: Int64
    prop p4: Int64
    mut static prop p5: Int32
}

class A {}

extend A <: I {
    <!PROPERTY_HAVE_SAME_DECLARATION_IN_INHERIT_MUT!>static prop <!WEAK_VISIBILITY!>p1<!>: Int64 {
        get() {
            0
        }
    }<!>
    <!PROPERTY_HAVE_SAME_DECLARATION_IN_INHERIT_MUT!>prop <!WEAK_VISIBILITY!>p2<!>: Int64 {
        get() {
            0
        }
    }<!>
    <!PROPERTY_HAVE_SAME_DECLARATION_IN_INHERIT_IMMUT!>mut static prop <!WEAK_VISIBILITY!>p3<!>: Int64 {
        get() {
            0
        }
        set(v) {}
    }<!>
    <!PROPERTY_HAVE_SAME_DECLARATION_IN_INHERIT_IMMUT!>mut prop <!WEAK_VISIBILITY!>p4<!>: Int64 {
        get() {
            0
        }
        set(v) {}
    }<!>
    <!PROPERTY_HAVE_SAME_DECLARATION_IN_INHERIT_MUT!>static prop <!PROPERTY_OVERRIDE_IMPLEMENT_TYPE_DIFF, WEAK_VISIBILITY!>p5<!>: Int64 {
        get() {
            0
        }
    }<!>
}
