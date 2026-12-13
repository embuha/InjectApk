package app.froud.apkinject.nav

import android.net.Uri

object Routes {
    const val SPLASH = "splash"
    const val PERMISSIONS = "permissions"
    const val DOCUMENT = "document"
    const val HOME = "home"
    const val ANTISPLIT = "antisplit"
    const val FILES = "files"
    const val HISTORY = "history"
    const val ABOUT = "about"

    const val INJECT_PATTERN = "inject?path={path}&packageName={packageName}&installed={installed}"

    fun inject(path: String, packageName: String, installed: Boolean): String =
        "inject?path=${Uri.encode(path)}&packageName=${Uri.encode(packageName)}&installed=$installed"

    const val ANTISPLIT_NEW_PATTERN = "antisplit/new?path={path}"

    fun antisplit(path: String): String = "antisplit/new?path=${Uri.encode(path)}"
}
