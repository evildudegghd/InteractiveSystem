package com.lagersystem.interactivesystem.data.repository

import com.google.gson.Gson
import com.lagersystem.interactivesystem.data.PreferenceManager
import com.lagersystem.interactivesystem.data.item.Item
import com.lagersystem.interactivesystem.data.item.ItemDao
import com.lagersystem.interactivesystem.data.log.ActionType
import com.lagersystem.interactivesystem.data.log.LogDao
import com.lagersystem.interactivesystem.data.log.LogEntry
import com.lagersystem.interactivesystem.data.model.SyncData
import com.lagersystem.interactivesystem.data.user.User
import com.lagersystem.interactivesystem.data.user.UserDao
import com.lagersystem.interactivesystem.data.user.UserRole
import com.lagersystem.interactivesystem.data.warehouse.Warehouse
import com.lagersystem.interactivesystem.data.warehouse.WarehouseDao
import com.lagersystem.interactivesystem.data.packinglist.*
import com.lagersystem.interactivesystem.sync.CloudSyncProvider
import com.lagersystem.interactivesystem.sync.CloudSyncService
import com.lagersystem.interactivesystem.util.SecurityUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.withContext
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class InventoryRepository @Inject constructor(
    private val itemDao: ItemDao,
    private val warehouseDao: WarehouseDao,
    private val userDao: UserDao,
    private val logDao: LogDao,
    private val packingListDao: PackingListDao,
    private val syncProvider: CloudSyncProvider,
    private val preferenceManager: PreferenceManager
) {
    private val gson = Gson()

    private fun parseSyncData(json: String?): SyncData? {
        if (json.isNullOrBlank() || json.trim().startsWith("<")) return null
        return try {
            gson.fromJson(json, SyncData::class.java)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private val _syncStatus = MutableStateFlow<SyncStatus>(SyncStatus.Idle)
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    sealed class SyncStatus {
        object Idle : SyncStatus()
        object Checking : SyncStatus()
        object Success : SyncStatus()
        data class Error(val message: String) : SyncStatus()
        data class Conflict(val cloudData: SyncData, val etag: String) : SyncStatus()
    }

    val recentWarehouseIds: Flow<List<Long>> = preferenceManager.recentWarehouseIds

    suspend fun addRecentWarehouse(warehouseId: Long) {
        preferenceManager.addRecentWarehouse(warehouseId)
    }

    suspend fun checkSync(isFirstCheckAfterSetup: Boolean = false, isBackgroundSync: Boolean = false) = withContext(Dispatchers.IO) {
        _syncStatus.value = SyncStatus.Checking
        val url = preferenceManager.webDavUrl.first() ?: return@withContext
        val user = preferenceManager.webDavUser.first() ?: return@withContext
        val pass = preferenceManager.webDavPass.first() ?: return@withContext
        val lastEtag = preferenceManager.lastSyncEtag.first()
        val service = syncProvider.getService()
        service.configure(url, user, pass)
        
        val response = service.getFileWithMeta("inventory.isdb")
        
        if (response.isError) {
            _syncStatus.value = SyncStatus.Error("Verbindung zum Server fehlgeschlagen.")
            return@withContext
        }

        if (response.isNotFound) {
            val legacy = service.getFileWithMeta("inventory_sync.json")
            if (!legacy.isNotFound && !legacy.isError && legacy.content != null) {
                if (legacy.etag != null) {
                    preferenceManager.saveLastSyncEtag(legacy.etag)
                }
                _syncStatus.value = SyncStatus.Success
                return@withContext
            }
            if (!isFirstCheckAfterSetup) {
                uploadLocalState(null)
            } else {
                _syncStatus.value = SyncStatus.Success
            }
            return@withContext
        }

        val remoteEtag = response.etag?.trim()?.removeSurrounding("\"")
        if (isFirstCheckAfterSetup) {
            if (remoteEtag != null) {
                preferenceManager.saveLastSyncEtag(remoteEtag)
            }
            _syncStatus.value = SyncStatus.Success
            return@withContext
        }

        if (remoteEtag != lastEtag) {
            val cloudData = parseSyncData(response.content)
            if (cloudData != null) {
                if (isBackgroundSync) {
                    performOverwriteFromCloud(cloudData, remoteEtag ?: "")
                } else {
                    _syncStatus.value = SyncStatus.Conflict(cloudData, remoteEtag ?: "")
                }
            }
        } else {
            uploadLocalState(lastEtag)
        }
    }

    suspend fun forceDownloadMigration(): SyncData? = withContext(Dispatchers.IO) {
        _syncStatus.value = SyncStatus.Checking
        val url = preferenceManager.webDavUrl.first() ?: return@withContext null
        val user = preferenceManager.webDavUser.first() ?: return@withContext null
        val pass = preferenceManager.webDavPass.first() ?: return@withContext null
        val service = syncProvider.getService()
        service.configure(url, user, pass)
        
        val response = service.getFileWithMeta("inventory.isdb")
        val finalResponse = if (response.isNotFound || response.isError) service.getFileWithMeta("inventory_sync.json") else response
        
        if (finalResponse.content != null) {
            val cloudData = parseSyncData(finalResponse.content)
            if (cloudData != null) {
                performOverwriteFromCloud(cloudData, finalResponse.etag ?: "")
                cloudData
            } else {
                _syncStatus.value = SyncStatus.Error("Konnte heruntergeladene Daten nicht parsen.")
                null
            }
        } else {
            if (finalResponse.isError) {
                _syncStatus.value = SyncStatus.Error("Fehler beim Herunterladen der Daten.")
            } else {
                _syncStatus.value = SyncStatus.Error("Keine Migrationsdaten auf dem Server gefunden.")
            }
            null
        }
    }

    suspend fun performMerge(cloudData: SyncData, etag: String) = withContext(Dispatchers.IO) {
        mergeData(cloudData)
        uploadLocalState(etag)
    }

    suspend fun uploadSetupData(): Boolean = withContext(Dispatchers.IO) {
        val url = preferenceManager.webDavUrl.first()
        val user = preferenceManager.webDavUser.first()
        val pass = preferenceManager.webDavPass.first()
        if (url.isNullOrBlank() || user == null || pass == null) {
            _syncStatus.value = SyncStatus.Error("Cloud-Zugangsdaten fehlen.")
            return@withContext false
        }

        val service = syncProvider.getService()
        service.configure(url, user, pass)
        uploadLocalState(null)
        val meta = service.getFileWithMeta("inventory.isdb")
        if (!meta.isError && meta.etag != null) {
            preferenceManager.saveLastSyncEtag(meta.etag)
        }
        _syncStatus.value == SyncStatus.Success
    }

    suspend fun performOverwriteFromCloud(cloudData: SyncData, etag: String): SyncData = withContext(Dispatchers.IO) {
        mergeData(cloudData)
        preferenceManager.saveLastSyncEtag(etag.trim().removeSurrounding("\""))
        _syncStatus.value = SyncStatus.Success
        cloudData
    }

    suspend fun listBackups(): List<String> = withContext(Dispatchers.IO) {
        val service = syncProvider.getService()
        val url = preferenceManager.webDavUrl.first() ?: return@withContext emptyList()
        val user = preferenceManager.webDavUser.first() ?: return@withContext emptyList()
        val pass = preferenceManager.webDavPass.first() ?: return@withContext emptyList()
        service.configure(url, user, pass)
        service.listFiles("").filter { it.startsWith("inventory_") && it.endsWith(".isdb") }
    }

    suspend fun getBackupData(fileName: String): SyncData? = withContext(Dispatchers.IO) {
        val url = preferenceManager.webDavUrl.first() ?: return@withContext null
        val user = preferenceManager.webDavUser.first() ?: return@withContext null
        val pass = preferenceManager.webDavPass.first() ?: return@withContext null
        val service = syncProvider.getService()
        service.configure(url, user, pass)
        val response = service.getFileWithMeta(fileName)
        if (response.content != null) {
            val cloudData = parseSyncData(response.content)
            if (cloudData != null) {
                performOverwriteFromCloud(cloudData, response.etag ?: "")
                service.uploadFile("inventory.isdb", response.content, null)
                cloudData
            } else {
                _syncStatus.value = SyncStatus.Error("Backup konnte nicht geparst werden.")
                null
            }
        } else {
            _syncStatus.value = SyncStatus.Error("Backup $fileName nicht gefunden oder Fehler.")
            null
        }
    }

    suspend fun performRollback(fileName: String): SyncData? = withContext(Dispatchers.IO) {
        val url = preferenceManager.webDavUrl.first() ?: return@withContext null
        val user = preferenceManager.webDavUser.first() ?: return@withContext null
        val pass = preferenceManager.webDavPass.first() ?: return@withContext null
        val service = syncProvider.getService()
        service.configure(url, user, pass)
        val response = service.getFileWithMeta(fileName)
        if (response.content != null) {
            val cloudData = parseSyncData(response.content)
            if (cloudData != null) {
                performOverwriteFromCloud(cloudData, response.etag ?: "")
                service.uploadFile("inventory.isdb", response.content, null)
                cloudData
            } else {
                _syncStatus.value = SyncStatus.Error("Backup konnte nicht geparst werden.")
                null
            }
        } else {
            _syncStatus.value = SyncStatus.Error("Backup $fileName nicht gefunden oder Fehler.")
            null
        }
    }

    private suspend fun uploadLocalState(ifMatchEtag: String?) {
        val allWarehouses = warehouseDao.getAllWarehousesSync()
        val allPackingLists = packingListDao.getAllPackingListsSync().map { entity ->
            PackingList(
                id = entity.id,
                warehouseId = entity.warehouseId,
                title = entity.title,
                createdBy = entity.createdBy,
                items = entity.items,
                timestamp = entity.timestamp
            )
        }
        val localData = SyncData(
            items = itemDao.getAllItemsSync(),
            warehouses = allWarehouses,
            users = userDao.getAllUsersSync(),
            logs = logDao.getAllLogsSync(),
            packingLists = allPackingLists
        )
        val json = gson.toJson(localData)
        val service = syncProvider.getService()
        
        val remote = service.getFileWithMeta("inventory.isdb")
        val remoteData = parseSyncData(remote.content)
        
        val isDifferent = remoteData == null || 
                          remoteData.items != localData.items ||
                          remoteData.warehouses != localData.warehouses ||
                          remoteData.users != localData.users ||
                          remoteData.logs != localData.logs ||
                          remoteData.packingLists != localData.packingLists

        if (!remote.isError && isDifferent) {
            rotateBackups(service, json)
            val success = service.uploadFile("inventory.isdb", json, ifMatchEtag)
            if (success) {
                val fresh = service.getFileWithMeta("inventory.isdb")
                preferenceManager.saveLastSyncEtag(fresh.etag)
                _syncStatus.value = SyncStatus.Success
            } else {
                _syncStatus.value = SyncStatus.Error("Upload fehlgeschlagen.")
            }
        } else if (!remote.isError) {
            preferenceManager.saveLastSyncEtag(remote.etag)
            _syncStatus.value = SyncStatus.Success
        } else {
            _syncStatus.value = SyncStatus.Error("Konnte Server-Status für Upload nicht prüfen.")
        }
    }

    private suspend fun rotateBackups(service: CloudSyncService, currentJson: String) {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val backupName = "inventory_$timestamp.isdb"
        val allFiles = service.listFiles("").filter { it.startsWith("inventory_") && it.endsWith(".isdb") }.sorted()
        service.uploadFile(backupName, currentJson, null)
        if (allFiles.size >= 5) {
            val oldest = allFiles.first()
            service.deleteFile(oldest)
        }
    }

    suspend fun getItemByInventoryNumber(inventoryNumber: String) = itemDao.getItemByInventoryNumber(inventoryNumber)
    suspend fun getAllItemsSync() = itemDao.getAllItemsSync()
    
    fun getPackingLists(warehouseId: Long): Flow<List<PackingList>> {
        return packingListDao.getPackingLists(warehouseId).map { entities ->
            entities.map { entity ->
                PackingList(
                    id = entity.id,
                    warehouseId = entity.warehouseId,
                    title = entity.title,
                    createdBy = entity.createdBy,
                    items = entity.items,
                    timestamp = entity.timestamp
                )
            }
        }
    }

    suspend fun savePackingList(warehouseId: Long, packingList: PackingList) = withContext(Dispatchers.IO) {
        val entity = PackingListEntity(
            id = packingList.id,
            warehouseId = packingList.warehouseId,
            title = packingList.title,
            createdBy = packingList.createdBy,
            items = packingList.items,
            timestamp = packingList.timestamp
        )
        packingListDao.insertPackingList(entity)
    }

    suspend fun deletePackingList(warehouseId: Long, id: String) = withContext(Dispatchers.IO) {
        packingListDao.deletePackingListById(id)
    }

    fun searchItems(query: String) = itemDao.searchItems(query)
    fun getItemsByWarehouse(warehouseId: Long) = itemDao.getItemsByWarehouse(warehouseId)
    fun getAllWarehouses() = warehouseDao.getAllWarehouses()
    suspend fun getAllWarehousesSync() = warehouseDao.getAllWarehousesSync()
    fun getAllUsers() = userDao.getAllUsers()
    fun getAllLogs() = logDao.getAllLogs()
    suspend fun getAllLogsSync() = logDao.getAllLogsSync()

    suspend fun getFolders(path: String): List<String> = withContext(Dispatchers.IO) {
        val service = syncProvider.getService()
        val url = preferenceManager.webDavUrl.first() ?: return@withContext emptyList()
        val user = preferenceManager.webDavUser.first() ?: return@withContext emptyList()
        val pass = preferenceManager.webDavPass.first() ?: return@withContext emptyList()
        service.configure(url, user, pass)
        searchFolders(service, "", path.trim('/'))
    }

    private suspend fun searchFolders(service: CloudSyncService, currentPath: String, target: String): List<String> {
        val folders = mutableListOf<String>()
        try {
            val list = service.listFiles(currentPath)
            for (item in list) {
                val fullPath = if (currentPath.isEmpty()) item else "$currentPath/$item"
                if (item.endsWith("/")) {
                    val folderName = item.trim('/')
                    val cleanFullPath = fullPath.trim('/')
                    if (cleanFullPath.equals(target, ignoreCase = true) || folderName.equals(target.substringAfterLast('/'), ignoreCase = true)) {
                        folders.add("/$cleanFullPath")
                    }
                    folders.addAll(searchFolders(service, cleanFullPath, target))
                }
            }
        } catch (_: Exception) {}
        return folders
    }

    suspend fun createFolder(folderName: String, path: String): Boolean = withContext(Dispatchers.IO) {
        val service = syncProvider.getService()
        val url = preferenceManager.webDavUrl.first() ?: return@withContext false
        val user = preferenceManager.webDavUser.first() ?: return@withContext false
        val pass = preferenceManager.webDavPass.first() ?: return@withContext false
        service.configure(url, user, pass)
        service.createFolder(folderName, path)
    }

    suspend fun updateCloudPath(newPath: String) = withContext(Dispatchers.IO) {
        val url = preferenceManager.webDavUrl.first() ?: return@withContext
        val service = syncProvider.getService()
        val user = preferenceManager.webDavUser.first() ?: return@withContext
        val pass = preferenceManager.webDavPass.first() ?: return@withContext
        service.configure(url, user, pass)
        val meta = service.getFileWithMeta("inventory.isdb")
        if (meta.content != null) {
            val cleanPath = if (newPath.startsWith("/")) newPath else "/$newPath"
            val uri = URI(url)
            val newUrl = "${uri.scheme}://${uri.host}${if (uri.port != -1) ":${uri.port}" else ""}$cleanPath"
            service.configure(newUrl, user, pass)
            service.uploadFile("inventory.isdb", meta.content, null)
            preferenceManager.saveWebDavSettings(newUrl, user, pass, preferenceManager.cloudProtocol.first())
        }
    }

    suspend fun insertUser(user: User) = userDao.insertUser(user)
    suspend fun deleteUser(user: User) = userDao.deleteUser(user)

    suspend fun changeOwnPassword(user: User, currentPassword: String, newPassword: String): String? {
        val currentHash = SecurityUtils.hashPassword(currentPassword)
        if (user.passwordHash != null && user.passwordHash != currentHash) {
            return "Das aktuelle Passwort ist falsch."
        }
        val newHash = SecurityUtils.hashPassword(newPassword)
        val updatedUser = user.copy(
            passwordHash = newHash,
            isTemporaryPassword = false,
            lastModified = System.currentTimeMillis()
        )
        userDao.updateUser(updatedUser)
        if (updatedUser.role == UserRole.ADMIN) {
            preferenceManager.setAdminPassword(newHash)
        }
        return null
    }

    suspend fun renameUser(oldUser: User, newName: String, newPasswordHash: String?, isTemporary: Boolean = false) = withContext(Dispatchers.IO) {
        val updated = oldUser.copy(
            name = newName,
            passwordHash = newPasswordHash ?: oldUser.passwordHash,
            isTemporaryPassword = isTemporary,
            lastModified = System.currentTimeMillis()
        )
        userDao.updateUser(updated)
        if (updated.role == UserRole.ADMIN && updated.passwordHash != null) {
            preferenceManager.setAdminPassword(updated.passwordHash)
        }
    }

    suspend fun insertItem(item: Item) = itemDao.insertItem(item)

    suspend fun renameItem(oldItem: Item, newItem: Item) = withContext(Dispatchers.IO) {
        itemDao.deleteItem(oldItem)
        itemDao.insertItem(newItem)
    }

    suspend fun performDeleteItem(item: Item) = itemDao.deleteItem(item)
    suspend fun deleteWarehouse(warehouse: Warehouse) = warehouseDao.deleteWarehouse(warehouse)
    suspend fun createWarehouse(name: String, height: Int, length: Int): Long {
        return warehouseDao.insertWarehouse(Warehouse(name = name, height = height, length = length))
    }

    suspend fun importIsdb(json: String) = withContext(Dispatchers.IO) {
        val data = parseSyncData(json) ?: return@withContext
        data.warehouses.forEach { warehouseDao.insertWarehouse(it) }
        data.items.forEach { itemDao.insertItem(it.copy(serialNumbers = it.serialNumbers.orEmpty())) }
        data.users.forEach { 
            userDao.insertUser(it)
            if (it.role == UserRole.ADMIN && it.passwordHash != null) {
                preferenceManager.setAdminPassword(it.passwordHash)
            }
        }
        data.logs.forEach { logDao.insertLog(it) }
        data.packingLists.forEach { pl ->
            val entity = PackingListEntity(
                id = pl.id,
                warehouseId = pl.warehouseId,
                title = pl.title,
                createdBy = pl.createdBy,
                items = pl.items,
                timestamp = pl.timestamp
            )
            packingListDao.insertPackingList(entity)
        }
    }

    suspend fun updateItemStock(inventoryNumber: String, amount: Int, userId: String, isReturn: Boolean): Long {
        val item = itemDao.getItemByInventoryNumber(inventoryNumber) ?: return -1L
        val newStock = if (isReturn) {
            minOf(item.maxStock, item.stock + amount)
        } else {
            maxOf(0, item.stock - amount)
        }
        val updatedItem = item.copy(stock = newStock, lastModified = System.currentTimeMillis())
        itemDao.updateItem(updatedItem)
        val action = if (isReturn) ActionType.RETURN else ActionType.LEND
        val timestamp = System.currentTimeMillis()
        return logDao.insertLog(
            LogEntry(timestamp = timestamp, userId = userId, itemId = inventoryNumber, action = action, amount = amount)
        )
    }

    suspend fun reportItemStatus(inventoryNumber: String, amount: Int, userId: String, isFound: Boolean) {
        if (amount <= 0) return
        val item = itemDao.getItemByInventoryNumber(inventoryNumber) ?: return
        val logs = logDao.getAllLogsSync().filter { it.itemId == inventoryNumber }
        val missing = maxOf(
            0,
            logs.filter {
                it.action == ActionType.MISSING || it.action == ActionType.LOST_WHILE_LENT
            }.sumOf { it.amount } -
                logs.filter { it.action == ActionType.FOUND }.sumOf { it.amount }
        )

        if (isFound) {
            if (amount > missing || item.stock + amount > item.maxStock) return
            itemDao.updateItem(item.copy(stock = item.stock + amount, lastModified = System.currentTimeMillis()))
            logDao.insertLog(LogEntry(userId = userId, itemId = inventoryNumber, action = ActionType.FOUND, amount = amount))
            return
        }

        val borrowed = maxOf(
            0,
            logs.filter { it.action == ActionType.LEND }.sumOf { it.amount } -
                logs.filter {
                    it.action == ActionType.RETURN || it.action == ActionType.LOST_WHILE_LENT
                }.sumOf { it.amount }
        )
        if (amount > item.stock + borrowed) return

        val missingFromStock = minOf(amount, item.stock)
        val missingFromLoans = amount - missingFromStock
        if (missingFromStock > 0) {
            itemDao.updateItem(item.copy(stock = item.stock - missingFromStock, lastModified = System.currentTimeMillis()))
            logDao.insertLog(
                LogEntry(userId = userId, itemId = inventoryNumber, action = ActionType.MISSING, amount = missingFromStock)
            )
        }
        if (missingFromLoans > 0) {
            logDao.insertLog(
                LogEntry(userId = userId, itemId = inventoryNumber, action = ActionType.LOST_WHILE_LENT, amount = missingFromLoans)
            )
        }
    }

    private suspend fun mergeData(cloudData: SyncData) {
        cloudData.items.forEach { cloudItem ->
            val localItem = itemDao.getItemByInventoryNumber(cloudItem.inventoryNumber)
            if (localItem == null || cloudItem.lastModified > localItem.lastModified) {
                itemDao.insertItem(cloudItem.copy(serialNumbers = cloudItem.serialNumbers.orEmpty()))
            }
        }
        cloudData.warehouses.forEach { cloudWarehouse ->
            val localWarehouses = warehouseDao.getAllWarehousesSync()
            if (!localWarehouses.any { it.id == cloudWarehouse.id }) {
                warehouseDao.insertWarehouse(cloudWarehouse)
            }
        }
        cloudData.users.forEach { cloudUser ->
            val localUser = userDao.getAllUsersSync().find { it.id == cloudUser.id }
            if (localUser == null) {
                userDao.insertUser(cloudUser)
                if (cloudUser.role == UserRole.ADMIN && cloudUser.passwordHash != null) {
                    preferenceManager.setAdminPassword(cloudUser.passwordHash)
                }
            } else if (cloudUser.lastModified > localUser.lastModified) {
                userDao.updateUser(cloudUser)
                if (cloudUser.role == UserRole.ADMIN && cloudUser.passwordHash != null) {
                    preferenceManager.setAdminPassword(cloudUser.passwordHash)
                }
            }
        }
        cloudData.logs.forEach { cloudLog ->
            val localLogs = logDao.getAllLogsSync()
            if (!localLogs.any { it.id == cloudLog.id }) {
                logDao.insertLog(cloudLog)
            }
        }
        cloudData.packingLists.forEach { cloudPl ->
            val entity = PackingListEntity(
                id = cloudPl.id,
                warehouseId = cloudPl.warehouseId,
                title = cloudPl.title,
                createdBy = cloudPl.createdBy,
                items = cloudPl.items,
                timestamp = cloudPl.timestamp
            )
            val localLists = packingListDao.getAllPackingListsSync()
            if (!localLists.any { it.id == cloudPl.id }) {
                packingListDao.insertPackingList(entity)
            }
        }
    }
}
