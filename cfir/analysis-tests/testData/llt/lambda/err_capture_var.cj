


main() {
    var flag = false
    spawn <!USE_FUNC_CAPTURE_VAR_ALONE!>{
        =>
        var a = 1
        if (a + 1 == 2) {
            flag = true
        }
    }<!>
    return
}
