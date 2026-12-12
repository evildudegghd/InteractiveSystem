package com.lagersystem.interactivesystem.ui.packinglist

import android.content.Context
import android.content.Intent
import android.graphics.pdf.PdfDocument
import android.graphics.Canvas
import android.graphics.Paint
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import androidx.compose.animation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lagersystem.interactivesystem.data.item.Item
import com.lagersystem.interactivesystem.data.packinglist.PackingList
import com.lagersystem.interactivesystem.data.packinglist.PackingListItem
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun PackingListScreen(
    viewModel: PackingListViewModel,
    warehouseId: Long,
    isAdmin: Boolean,
    currentUserId: String,
    windowWidthSizeClass: WindowWidthSizeClass = WindowWidthSizeClass.Compact
) {
    LaunchedEffect(warehouseId) {
        viewModel.setWarehouseId(warehouseId)
    }

    val packingLists by viewModel.packingLists.collectAsStateWithLifecycle()
    val allItems by viewModel.allItems.collectAsStateWithLifecycle()
    var showCreateDialog by remember { mutableStateOf(false) }
    var selectedListForDetail by remember { mutableStateOf<PackingList?>(null) }
    var bulkLendList by remember { mutableStateOf<PackingList?>(null) }
    var bulkReturnList by remember { mutableStateOf<PackingList?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    val filteredLists = remember(packingLists, searchQuery) {
        if (searchQuery.isBlank()) packingLists
        else packingLists.filter { 
            it.title.contains(searchQuery, ignoreCase = true) || 
            it.createdBy.contains(searchQuery, ignoreCase = true) 
        }
    }

    val context = LocalContext.current
    val dateFormat = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
    val isExpanded = windowWidthSizeClass == WindowWidthSizeClass.Expanded

    Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            // Header & Search Bar matching WarehouseAdaptiveScreen style
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Packlisten",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${packingLists.size} Packlisten in diesem Lager",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = { showCreateDialog = true },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Neu")
                        }
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Packliste suchen...") },
                        leadingIcon = { Icon(Icons.Default.Search, null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, null)
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                }
            }

            // Content: Master-Detail for Expanded, List for Compact
            if (isExpanded) {
                Row(modifier = Modifier.fillMaxSize().weight(1f), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    // Left list
                    Box(modifier = Modifier.weight(0.4f).fillMaxHeight()) {
                        PackingListsListContent(
                            lists = filteredLists,
                            selectedListId = selectedListForDetail?.id,
                            dateFormat = dateFormat,
                            isAdmin = isAdmin,
                            onSelect = { selectedListForDetail = it },
                            onDelete = { viewModel.deletePackingList(warehouseId, it.id) }
                        )
                    }
                    VerticalDivider()
                    // Right detail
                    Box(modifier = Modifier.weight(0.6f).fillMaxHeight()) {
                        if (selectedListForDetail != null) {
                            PackingListDetailContent(
                                list = selectedListForDetail!!,
                                dateFormat = dateFormat,
                                onExportPdf = { exportAndSharePdf(context, selectedListForDetail!!, dateFormat) },
                                onBulkLend = { bulkLendList = selectedListForDetail },
                                onBulkReturn = { bulkReturnList = selectedListForDetail }
                            )
                        } else {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("Wähle eine Packliste aus", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxSize().weight(1f)) {
                    PackingListsListContent(
                        lists = filteredLists,
                        selectedListId = selectedListForDetail?.id,
                        dateFormat = dateFormat,
                        isAdmin = isAdmin,
                        onSelect = { selectedListForDetail = it },
                        onDelete = { viewModel.deletePackingList(warehouseId, it.id) }
                    )
                }
            }
        }
    }

    if (!isExpanded && selectedListForDetail != null) {
        PackingListDetailDialog(
            list = selectedListForDetail!!,
            dateFormat = dateFormat,
            onDismiss = { selectedListForDetail = null },
            onExportPdf = { exportAndSharePdf(context, selectedListForDetail!!, dateFormat) },
            onBulkLend = { bulkLendList = selectedListForDetail },
            onBulkReturn = { bulkReturnList = selectedListForDetail }
        )
    }

    if (bulkLendList != null) {
        BulkLendDialog(
            listTitle = bulkLendList!!.title,
            currentUserId = currentUserId,
            onDismiss = { bulkLendList = null },
            onConfirm = { borrower ->
                viewModel.bulkLendPackingList(bulkLendList!!, borrower)
                bulkLendList = null
            }
        )
    }

    if (bulkReturnList != null) {
        BulkReturnDialog(
            listTitle = bulkReturnList!!.title,
            onDismiss = { bulkReturnList = null },
            onConfirm = {
                viewModel.bulkReturnPackingList(bulkReturnList!!, currentUserId)
                bulkReturnList = null
            }
        )
    }

    if (showCreateDialog) {
        CreatePackingListDialog(
            allItems = allItems.filter { it.warehouseId == warehouseId },
            currentUserId = currentUserId,
            onDismiss = { showCreateDialog = false },
            onSave = { title, items ->
                viewModel.createPackingList(warehouseId, title, currentUserId, items)
                showCreateDialog = false
            }
        )
    }
}

@Composable
fun PackingListsListContent(
    lists: List<PackingList>,
    selectedListId: String?,
    dateFormat: SimpleDateFormat,
    isAdmin: Boolean,
    onSelect: (PackingList) -> Unit,
    onDelete: (PackingList) -> Unit
) {
    if (lists.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.ListAlt, null, modifier = Modifier.size(56.dp), tint = MaterialTheme.colorScheme.outline)
                Text("Keine Packlisten gefunden", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(lists, key = { it.id }) { list ->
                val isSelected = list.id == selectedListId
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ),
                    onClick = { onSelect(list) }
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(text = list.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(text = "Von: ${list.createdBy} • ${dateFormat.format(Date(list.timestamp))}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(text = "${list.items.sumOf { it.quantity }} Artikel (${list.items.size} Positionen)", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        if (isAdmin) {
                            IconButton(onClick = { onDelete(list) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Löschen", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PackingListDetailContent(
    list: PackingList,
    dateFormat: SimpleDateFormat,
    onExportPdf: () -> Unit,
    onBulkLend: () -> Unit = {},
    onBulkReturn: () -> Unit = {}
) {
    Card(
        modifier = Modifier.fillMaxSize(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(20.dp).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = list.title, style = MaterialTheme.typography.headlineSmall)
                    Text(text = "Erstellt von: ${list.createdBy} am ${dateFormat.format(Date(list.timestamp))}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(
                    onClick = onExportPdf,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Share, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("PDF Export")
                }
            }
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onBulkLend,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.ShoppingCart, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sammel-Ausleihe")
                }
                OutlinedButton(
                    onClick = onBulkReturn,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardReturn, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sammel-Rückgabe")
                }
            }

            HorizontalDivider()
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(list.items) { item ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = if (item.model.isNotBlank()) "${item.name} (${item.model})" else item.name, style = MaterialTheme.typography.bodyMedium)
                                Text(text = "Inv-Nr: ${item.inventoryNumber}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "${item.quantity}x",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PackingListDetailDialog(
    list: PackingList,
    dateFormat: SimpleDateFormat,
    onDismiss: () -> Unit,
    onExportPdf: () -> Unit,
    onBulkLend: () -> Unit,
    onBulkReturn: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(list.title)
                IconButton(onClick = onExportPdf) {
                    Icon(Icons.Default.Share, contentDescription = "Als PDF exportieren")
                }
            }
        },
        text = {
            Box(modifier = Modifier.fillMaxWidth().height(420.dp)) {
                PackingListDetailContent(
                    list = list,
                    dateFormat = dateFormat,
                    onExportPdf = onExportPdf,
                    onBulkLend = onBulkLend,
                    onBulkReturn = onBulkReturn
                )
            }
        },
        confirmButton = {
            Button(onClick = onExportPdf) {
                Icon(Icons.Default.Share, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text("Als PDF exportieren")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Schließen") }
        }
    )
}

@Composable
fun BulkLendDialog(
    listTitle: String,
    currentUserId: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var borrowerName by remember { mutableStateOf("") }
    var borrowerType by remember { mutableIntStateOf(0) } // 0: Person, 1: Klasse / Gruppe

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Packliste '$listTitle' ausleihen") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Sammel-Ausleihe für alle enthaltenen Artikel durchführen.", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = borrowerType == 0,
                        onClick = { borrowerType = 0 },
                        label = { Text("Person") }
                    )
                    FilterChip(
                        selected = borrowerType == 1,
                        onClick = { borrowerType = 1 },
                        label = { Text("Klasse / Gruppe") }
                    )
                }
                OutlinedTextField(
                    value = borrowerName,
                    onValueChange = { borrowerName = it },
                    label = { Text(if (borrowerType == 0) "Name des Ausleihers" else "Name der Klasse / Gruppe") },
                    placeholder = { Text(if (borrowerType == 0) "z. B. Max Mustermann" else "z. B. Klasse 10a") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = borrowerName.isNotBlank(),
                onClick = {
                    val finalBorrower = if (borrowerType == 1) "Klasse: ${borrowerName.trim()}" else borrowerName.trim()
                    onConfirm(finalBorrower)
                }
            ) {
                Text("Ausleihen")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Abbrechen") }
        }
    )
}

@Composable
fun BulkReturnDialog(
    listTitle: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Packliste '$listTitle' zurückgeben?") },
        text = { Text("Möchten Sie alle Artikel dieser Packliste wieder als zurückgegeben verbuchen?") },
        confirmButton = {
            Button(onClick = onConfirm) {
                Text("Rückgabe bestätigen")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Abbrechen") }
        }
    )
}

@Composable
fun CreatePackingListDialog(
    allItems: List<Item>,
    currentUserId: String,
    onDismiss: () -> Unit,
    onSave: (String, List<PackingListItem>) -> Unit
) {
    var title by remember { mutableStateOf("") }
    val selectedQuantities = remember { mutableStateMapOf<String, Int>() }
    var searchQuery by remember { mutableStateOf("") }

    val filteredItems = remember(allItems, searchQuery) {
        if (searchQuery.isBlank()) allItems
        else allItems.filter { it.name.contains(searchQuery, true) || it.inventoryNumber.contains(searchQuery, true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Neue Packliste erstellen") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().height(450.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Titel der Packliste") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Artikel in Lager suchen...") },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )
                Text("Artikel & Mengen festlegen:", style = MaterialTheme.typography.labelLarge)
                
                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filteredItems, key = { it.inventoryNumber }) { item ->
                        val qty = selectedQuantities[item.inventoryNumber] ?: 0
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp).fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text = if (item.model.isNotBlank()) "${item.name} (${item.model})" else item.name, style = MaterialTheme.typography.bodyMedium)
                                    Text(text = "Inv-Nr: ${item.inventoryNumber}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            if (qty > 0) selectedQuantities[item.inventoryNumber] = qty - 1
                                            if (qty - 1 <= 0) selectedQuantities.remove(item.inventoryNumber)
                                        },
                                        modifier = Modifier.size(36.dp),
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Text("-")
                                    }
                                    Text(text = qty.toString(), style = MaterialTheme.typography.bodyLarge)
                                    OutlinedButton(
                                        onClick = {
                                            selectedQuantities[item.inventoryNumber] = qty + 1
                                        },
                                        modifier = Modifier.size(36.dp),
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Text("+")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank() && selectedQuantities.isNotEmpty(),
                onClick = {
                    val listItems = selectedQuantities.mapNotNull { (invNum, q) ->
                        val item = allItems.find { it.inventoryNumber == invNum }
                        if (item != null && q > 0) {
                            PackingListItem(
                                inventoryNumber = item.inventoryNumber,
                                name = item.name,
                                model = item.model,
                                quantity = q
                            )
                        } else null
                    }
                    onSave(title, listItems)
                }
            ) {
                Text("Erstellen")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Abbrechen") }
        }
    )
}

fun exportAndSharePdf(context: Context, list: PackingList, dateFormat: SimpleDateFormat) {
    val pdfDocument = PdfDocument()
    val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 at 72 DPI
    val page = pdfDocument.startPage(pageInfo)
    val canvas = page.canvas
    val paint = Paint().apply {
        textSize = 12f
        isAntiAlias = true
    }
    val titlePaint = Paint().apply {
        textSize = 18f
        isFakeBoldText = true
        isAntiAlias = true
    }
    val headerPaint = Paint().apply {
        textSize = 12f
        isFakeBoldText = true
        isAntiAlias = true
    }

    var y = 50f
    val leftMargin = 40f
    val rightMargin = 555f

    canvas.drawText("PACKLISTE: ${list.title}", leftMargin, y, titlePaint)
    y += 25f
    canvas.drawText("Erstellt von: ${list.createdBy} am ${dateFormat.format(Date(list.timestamp))}", leftMargin, y, paint)
    y += 15f
    canvas.drawLine(leftMargin, y, rightMargin, y, paint)
    y += 25f

    canvas.drawText("Menge", leftMargin, y, headerPaint)
    canvas.drawText("Inventarnummer", leftMargin + 80f, y, headerPaint)
    canvas.drawText("Artikel / Modell", leftMargin + 220f, y, headerPaint)
    y += 8f
    canvas.drawLine(leftMargin, y, rightMargin, y, paint)
    y += 22f

    list.items.forEach { item ->
        if (y > 780f) {
            pdfDocument.finishPage(page)
            pdfDocument.startPage(pageInfo)
            y = 50f
        }
        canvas.drawText("${item.quantity}x", leftMargin, y, paint)
        canvas.drawText(item.inventoryNumber, leftMargin + 80f, y, paint)
        val nameModel = if (item.model.isNotBlank()) "${item.name} (${item.model})" else item.name
        canvas.drawText(nameModel, leftMargin + 220f, y, paint)
        y += 22f
    }

    y += 10f
    canvas.drawLine(leftMargin, y, rightMargin, y, paint)
    y += 25f
    canvas.drawText("Gesamtpositionen: ${list.items.size}   |   Gesamtmenge: ${list.items.sumOf { it.quantity }}", leftMargin, y, headerPaint)

    pdfDocument.finishPage(page)

    val file = File(context.cacheDir, "Packliste_${list.title.replace(Regex("[^A-Za-z0-9_]"), "_")}.pdf")
    try {
        pdfDocument.writeTo(FileOutputStream(file))
        pdfDocument.close()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Packliste als PDF exportieren"))
    } catch (e: Exception) {
        e.printStackTrace()
        pdfDocument.close()
    }
}
