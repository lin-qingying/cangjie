

func r(a: Future<Unit>): Bool {
    r(spawn <!TYPE_MISMATCH!>{
        =>
        if (true) {
            return false
        };
        true
    }<!>)
    return true
}

main() {
    0
}
