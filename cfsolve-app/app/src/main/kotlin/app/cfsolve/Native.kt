package app.cfsolve

object Native {
    init {
        System.loadLibrary("cfsolve_jni")
    }

    @JvmStatic
    external fun clear(profilePath: String, url: String): String
}
