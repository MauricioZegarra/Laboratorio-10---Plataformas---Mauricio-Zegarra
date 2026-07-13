package com.example.offlinefirstcatalog.data

import com.example.offlinefirstcatalog.data.local.ProductDao
import com.example.offlinefirstcatalog.data.local.ProductEntity
import com.example.offlinefirstcatalog.data.remote.ProductApi
import com.example.offlinefirstcatalog.util.NetworkMonitor
import kotlinx.coroutines.flow.Flow

/**
 * Resultado de un intento de sincronización, para que la UI pueda mostrar
 * algo más útil que "funcionó / no funcionó".
 */
sealed class SyncResult {
    object Success : SyncResult()
    object NoConnection : SyncResult()
    data class Error(val message: String) : SyncResult()
}

class ProductRepository(
    private val dao: ProductDao,
    private val api: ProductApi,
    private val networkMonitor: NetworkMonitor
) {
    // La UI SIEMPRE observa Room, nunca la red directamente
    fun getProducts(): Flow<List<ProductEntity>> = dao.getProducts()

    fun getPendingCount(): Flow<Int> = dao.getPendingCount()

    /**
     * Descarga productos remotos y los fusiona con la copia local,
     * resolviendo conflictos por timestamp (last write wins en el más reciente).
     */
    private suspend fun syncFromRemote() {
        val remoteProducts = api.getProducts()

        remoteProducts.forEach { remoteDto ->
            val local = dao.getProductById(remoteDto.id)
            val remoteEntity = remoteDto.toEntity()

            val resolved = if (local == null) {
                remoteEntity
            } else {
                resolveConflict(local, remoteEntity)
            }
            dao.insertOne(resolved)
        }
    }

    /**
     * Sube al servidor los cambios locales pendientes (creados/editados offline).
     * Si una subida individual falla, se deja pendiente para el siguiente ciclo
     * en vez de abortar todo el lote.
     */
    private suspend fun pushPendingChanges() {
        val pending = dao.getPendingProducts()
        pending.forEach { entity ->
            try {
                api.updateProduct(entity.id, entity.toDto())
                dao.markAsSynced(entity.id)
            } catch (e: Exception) {
                // Se reintenta en el siguiente ciclo (WorkManager) o al pedir sync manual
            }
        }
    }

    /** Edición local mientras se está offline (o con conexión) */
    suspend fun updateProductLocally(id: Int, name: String, price: Double) {
        val existing = dao.getProductById(id)
        val entity = ProductEntity(
            id = id,
            name = name,
            price = price,
            updatedAt = System.currentTimeMillis(),
            isPendingSync = true,
            isDeletedLocally = existing?.isDeletedLocally ?: false
        )
        dao.insertOne(entity)
    }

    /** Estrategia de resolución: gana el registro con updatedAt más reciente,
     *  salvo que el local tenga cambios pendientes de subir (prioridad local). */
    private fun resolveConflict(local: ProductEntity, remote: ProductEntity): ProductEntity {
        if (local.isPendingSync) return local
        return if (remote.updatedAt > local.updatedAt) remote else local
    }

    /**
     * Sincronización completa: primero sube lo local, luego baja lo remoto.
     * Devuelve un SyncResult para que la UI informe al usuario de forma clara.
     */
    suspend fun fullSync(): SyncResult {
        if (!networkMonitor.isConnected()) return SyncResult.NoConnection

        return try {
            pushPendingChanges()
            syncFromRemote()
            SyncResult.Success
        } catch (e: Exception) {
            SyncResult.Error(e.message ?: "Error desconocido")
        }
    }
}