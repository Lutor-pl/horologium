/*
 * Horologium – Wecker für Handy und Watch
 * © 2026 Lutor. Alle Rechte vorbehalten.
 */
// Gemeinsame Signier- und Versionslogik für Handy- und Watch-App.
// Schlüssel kommt aus keystore.properties (lokal) oder aus Umgebungsvariablen (GitHub Actions).
import java.util.Properties

val props = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun cfg(key: String, env: String): String? = props.getProperty(key) ?: System.getenv(env)

extra["signStoreFile"] = cfg("storeFile", "SIGNING_KEYSTORE_FILE")
extra["signStorePassword"] = cfg("storePassword", "SIGNING_KEYSTORE_PASSWORD")
extra["signKeyAlias"] = cfg("keyAlias", "SIGNING_KEY_ALIAS")
extra["signKeyPassword"] = cfg("keyPassword", "SIGNING_KEY_PASSWORD")
// Versionscode steigt mit jeder Minute seit 1.1.2026 – Updates sind dadurch immer "neuer".
extra["autoVersionCode"] = ((System.currentTimeMillis() / 60000L) - 29_453_760L).toInt().coerceAtLeast(1)
