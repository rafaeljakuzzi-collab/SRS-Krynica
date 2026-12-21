package app.nexus.core.settings

/** Choices the user made for this device. */
interface SettingsRepository {
    suspend fun get(name: String): String?
    suspend fun set(name: String, value: String)
}
