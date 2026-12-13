package app.froud.testapp

/** Native crash helper kept separate so the signal path is explicit. */
object CrashNative {

    fun segfault() {
        android.os.Process.sendSignal(android.os.Process.myPid(), 11)
    }
}
