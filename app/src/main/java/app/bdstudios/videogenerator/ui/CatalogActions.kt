package app.bdstudios.videogenerator.ui

import app.bdstudios.videogenerator.BdApp
import app.bdstudios.videogenerator.discovery.CatalogueUnavailable
import app.bdstudios.videogenerator.discovery.Catalogues
import app.bdstudios.videogenerator.discovery.CheckResult
import app.bdstudios.videogenerator.discovery.Points
import app.bdstudios.videogenerator.net.ApiException
import app.bdstudios.videogenerator.net.toProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** "Tes koneksi" and "Perbarui katalog", shared by Home and API Manager. */
object CatalogActions {

    suspend fun check(app: BdApp, providerId: String): CheckResult = withContext(Dispatchers.IO) {
        val entity = app.database.providers().byId(providerId) ?: return@withContext CheckResult(false, "Provider tidak ditemukan.")
        val key = app.providers.secret(entity) ?: return@withContext CheckResult(false, "Key tersimpan tidak bisa dibuka. Masukkan ulang key.").also {
            app.providers.recordCheck(providerId, false, it.note, null)
        }
        val provider = entity.toProvider(key)
        val result = try {
            Catalogues.forProvider(app.http, provider).check(provider, key)
        } catch (error: ApiException) {
            CheckResult(false, error.error.friendly)
        } catch (error: Exception) {
            CheckResult(false, error.message ?: "Gagal")
        }
        app.providers.recordCheck(providerId, result.ok, result.note, result.balance)
        result
    }

    /** Reads the catalogue again. When the provider has none, the old rows stay and the note says why. */
    suspend fun refresh(app: BdApp, providerId: String): CheckResult = withContext(Dispatchers.IO) {
        val entity = app.database.providers().byId(providerId) ?: return@withContext CheckResult(false, "Provider tidak ditemukan.")
        val key = app.providers.secret(entity) ?: return@withContext CheckResult(false, "Key tersimpan tidak bisa dibuka. Masukkan ulang key.")
        val provider = entity.toProvider(key)
        try {
            val models = Catalogues.forProvider(app.http, provider).models(provider, key)
            app.models.replace(providerId, models)
            app.providers.recordRefresh(providerId, models.size)
            val credits = runCatching {
                app.http.json(provider, key, "GET", "/credits").optJSONObject("data")?.optDouble("available_idr", Double.NaN)?.takeIf { !it.isNaN() }
            }.getOrNull()
            if (credits != null) app.providers.recordCheck(providerId, true, entity.lastCheckNote ?: "Terhubung", Points.text(credits))
            CheckResult(true, "Katalog diperbarui · ${models.size} model")
        } catch (error: CatalogueUnavailable) {
            CheckResult(false, error.message ?: "Katalog otomatis tidak tersedia.")
        } catch (error: ApiException) {
            CheckResult(false, error.error.friendly)
        } catch (error: Exception) {
            CheckResult(false, error.message ?: "Gagal")
        }
    }
}
