package com.snackcenter.pos.ui.screens

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.snackcenter.pos.data.Bill
import com.snackcenter.pos.data.BillItem
import com.snackcenter.pos.ui.BillingViewModel
import com.snackcenter.pos.ui.CartItem
import com.snackcenter.pos.ui.components.CategoryTabButton
import com.snackcenter.pos.ui.components.CashPaymentDialog
import com.snackcenter.pos.ui.components.ShopHeader
import com.snackcenter.pos.ui.components.SnackTile
import com.snackcenter.pos.ui.components.UpiPaymentDialog

@Composable
fun MainBillingScreen(viewModel: BillingViewModel) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    // Collect States
    val availableItems by viewModel.availableItems.collectAsState()
    val cart by viewModel.cart.collectAsState()
    val cartTotal by viewModel.cartTotal.collectAsState()
    val shopSettings by viewModel.shopSettings.collectAsState()
    val todayBills by viewModel.todayBills.collectAsState()
    val todayBillItems by viewModel.todayBillItems.collectAsState()

    // Dialog state controllers
    var activeCategory by remember { mutableStateOf("Beverages") }
    var showCashDialog by remember { mutableStateOf(false) }
    var showUpiDialog by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }
    
    // Receipt popup controllers
    var showSuccessDialog by remember { mutableStateOf(false) }
    var lastSavedBill by remember { mutableStateOf<Bill?>(null) }
    var lastSavedBillItems by remember { mutableStateOf<List<BillItem>>(emptyList()) }

    val categories = listOf(
        Pair("Beverages", "☕"),
        Pair("Snacks", "🍔"),
        Pair("Sandwiches", "🥪"),
        Pair("Chaat", "🥗"),
        Pair("Extras", "🥨")
    )

    val filteredItems = availableItems.filter { it.category == activeCategory }

    // Execute billing success flow
    val handleBillCheckoutComplete: (Long, Bill, List<BillItem>) -> Unit = { _, bill, items ->
        lastSavedBill = bill
        lastSavedBillItems = items
        showSuccessDialog = true
        // Auto trigger bluetooth thermal print if configured
        if (shopSettings.printerMacAddress.isNotEmpty()) {
            viewModel.triggerPrint(bill, items)
        }
    }

    if (isLandscape) {
        // Landscape Mode Layout (Left Grid Menu, Right Cart Column Panel)
        Row(modifier = Modifier.fillMaxSize()) {
            // Left menu side
            Column(
                modifier = Modifier
                    .weight(0.68f)
                    .fillMaxHeight()
                    .padding(12.dp)
            ) {
                ShopHeader(
                    settings = shopSettings,
                    trailingContent = {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(24.dp))
                                .background(Color.White.copy(alpha = 0.2f))
                                .clickable { showHistoryDialog = true }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF4CAF50))
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${todayBills.size} bills | ₹${String.format("%.0f", todayBills.sumOf { it.totalAmount })}",
                                    color = Color.White,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                )
                Spacer(modifier = Modifier.height(10.dp))

                // Scrollable categories tab
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(categories) { category ->
                        CategoryTabButton(
                            title = category.first,
                            icon = category.second,
                            isSelected = activeCategory == category.first,
                            onClick = { activeCategory = category.first }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))

                // Menu items grid
                if (filteredItems.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No active snacks in this category.\nAdd items in Menu Settings!",
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(1),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredItems) { snack ->
                            val cartItem = cart.firstOrNull { it.item.id == snack.id }
                            val cartQty = cartItem?.quantity ?: 0
                            SnackTile(
                                item = snack,
                                onClick = { viewModel.addToCart(snack) },
                                onRemoveClick = { viewModel.removeFromCart(snack) },
                                cartQuantity = cartQty
                            )
                        }
                    }
                }
            }

            // Right cart panel side
            Column(
                modifier = Modifier
                    .weight(0.32f)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(16.dp)
            ) {
                Text(
                    text = "Current Order Cart",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                // Scrollable cart items list
                Box(modifier = Modifier.weight(1f)) {
                    if (cart.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Cart is Empty\nTap menu items to add",
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                            )
                        }
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(cart) { cartItem ->
                                CartRow(
                                    cartItem = cartItem,
                                    onAdd = { viewModel.addToCart(cartItem.item) },
                                    onRemove = { viewModel.removeFromCart(cartItem.item) },
                                    onUpdateNotes = { notes -> viewModel.updateCartItemNotes(cartItem.item, notes) }
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))
                            }
                        }
                    }
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                    modifier = Modifier.padding(vertical = 12.dp)
                )

                // Total display
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Total Amount Due:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                    Text(
                        text = "₹${String.format("%.2f", cartTotal)}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Bottom Checkout controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.clearCart() },
                        enabled = cart.isNotEmpty(),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.weight(0.35f)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Clear Order")
                    }

                    Button(
                        onClick = { showCashDialog = true },
                        enabled = cart.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary
                        ),
                        modifier = Modifier.weight(0.65f)
                    ) {
                        Text("CASH", fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = { showUpiDialog = true },
                    enabled = cart.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("UPI PAYMENT (QR)", fontWeight = FontWeight.Black)
                }
            }
        }
    } else {
        // Mobile Portrait Mode Layout (Vertically split, overlay checkout sheet at bottom)
        Column(modifier = Modifier.fillMaxSize()) {
            ShopHeader(
                settings = shopSettings,
                modifier = Modifier.padding(8.dp),
                trailingContent = {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color.White.copy(alpha = 0.2f))
                            .clickable { showHistoryDialog = true }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF4CAF50))
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${todayBills.size} bills | ₹${String.format("%.0f", todayBills.sumOf { it.totalAmount })}",
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            )

            // Horizontally scrolling categories tab
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(categories) { category ->
                    CategoryTabButton(
                        title = category.first,
                        icon = category.second,
                        isSelected = activeCategory == category.first,
                        onClick = { activeCategory = category.first }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Grid menu filling core screen
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp)
            ) {
                if (filteredItems.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No active snacks in this category.\nAdd items in Menu Settings!",
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(1),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredItems) { snack ->
                            val cartItem = cart.firstOrNull { it.item.id == snack.id }
                            val cartQty = cartItem?.quantity ?: 0
                            SnackTile(
                                item = snack,
                                onClick = { viewModel.addToCart(snack) },
                                onRemoveClick = { viewModel.removeFromCart(snack) },
                                cartQuantity = cartQty
                            )
                        }
                    }
                }
            }

            // Fixed thin Cart bar at bottom of mobile portrait screen
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    // Mobile Cart Summary Info
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Items: ${cart.sumOf { it.quantity }} | Total: ₹${String.format("%.2f", cartTotal)}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (cart.isNotEmpty()) {
                            Text(
                                text = "Clear",
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable { viewModel.clearCart() }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Quick mobile pay checkout triggers
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showCashDialog = true },
                            enabled = cart.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("PAY CASH", fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = { showUpiDialog = true },
                            enabled = cart.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("PAY UPI (QR)", fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }
    }

    // --- OVERLAYS & PROCESS DIALOGS ---

    if (showCashDialog) {
        CashPaymentDialog(
            totalAmount = cartTotal,
            onDismiss = { showCashDialog = false },
            onConfirm = { paid, change ->
                showCashDialog = false
                viewModel.checkout("CASH", paid, change, handleBillCheckoutComplete)
            }
        )
    }

    if (showUpiDialog) {
        UpiPaymentDialog(
            totalAmount = cartTotal,
            settings = shopSettings,
            onDismiss = { showUpiDialog = false },
            onConfirm = {
                showUpiDialog = false
                viewModel.checkout("ONLINE", cartTotal, 0.0, handleBillCheckoutComplete)
            }
        )
    }

    if (showSuccessDialog && lastSavedBill != null) {
        InvoiceSuccessDialog(
            bill = lastSavedBill!!,
            items = lastSavedBillItems,
            viewModel = viewModel,
            onDismiss = { showSuccessDialog = false },
            onPrint = { viewModel.triggerPrint(lastSavedBill!!, lastSavedBillItems) },
            onShare = { viewModel.shareReceiptIntent(context, lastSavedBill!!, lastSavedBillItems) },
            onDownload = { viewModel.downloadReceiptFile(context, lastSavedBill!!, lastSavedBillItems) }
        )
    }

    if (showHistoryDialog) {
        DailyHistoryDialog(
            bills = todayBills,
            allBillItems = todayBillItems,
            viewModel = viewModel,
            onDismiss = { showHistoryDialog = false },
            onPrint = { b, items -> viewModel.triggerPrint(b, items) },
            onShare = { b, items -> viewModel.shareReceiptIntent(context, b, items) },
            onDownload = { b, items -> viewModel.downloadReceiptFile(context, b, items) }
        )
    }
}

@Composable
fun CartRow(
    cartItem: CartItem,
    onAdd: () -> Unit,
    onRemove: () -> Unit,
    onUpdateNotes: (String) -> Unit
) {
    var showCustomizeDialog by remember { mutableStateOf(false) }

    if (showCustomizeDialog) {
        CustomNotesDialog(
            currentNotes = cartItem.notes,
            onDismiss = { showCustomizeDialog = false },
            onSave = onUpdateNotes
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(0.55f)) {
            Text(
                text = cartItem.item.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            
            if (cartItem.notes.isNotEmpty()) {
                Text(
                    text = "📝 ${cartItem.notes}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .clickable { showCustomizeDialog = true }
                )
            } else {
                Text(
                    text = "+ Add Notes",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .clickable { showCustomizeDialog = true }
                )
            }

            Text(
                text = "₹${String.format("%.2f", cartItem.item.price)} each",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                modifier = Modifier.padding(top = 2.dp)
            )
        }

        // Toggles quantity control (+ / -)
        Row(
            modifier = Modifier.weight(0.45f),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onRemove,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Icon(
                    Icons.Default.Remove,
                    contentDescription = "Reduce qty",
                    modifier = Modifier.size(16.dp)
                )
            }

            Text(
                text = "${cartItem.quantity}",
                fontWeight = FontWeight.Black,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(36.dp)
            )

            IconButton(
                onClick = onAdd,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            ) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = "Increase qty",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun InvoiceSuccessDialog(
    bill: Bill,
    items: List<BillItem>,
    viewModel: BillingViewModel,
    onDismiss: () -> Unit,
    onPrint: () -> Unit,
    onShare: () -> Unit,
    onDownload: () -> Unit
) {
    var showPreview by remember { mutableStateOf(false) }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(24.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (!showPreview) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFE8F5E9)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = "✅", fontSize = 28.sp)
                    }

                    Text(
                        text = "Bill Generated Successfully!",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "Invoice Number: #${bill.id}\nTotal Amount: ₹${String.format("%.2f", bill.totalAmount)}",
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                    // Show Bill and Download Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showPreview = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Visibility, contentDescription = "Show Bill")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Show Bill")
                        }

                        OutlinedButton(
                            onClick = onDownload,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = "Download")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Download")
                        }
                    }

                    // Actions: Bluetooth Printing and WhatsApp Sharing
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onPrint,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Print, contentDescription = "Print")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Print Bill")
                        }

                        Button(
                            onClick = onShare,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF25D366) // Brand Green for WhatsApp
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Share")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Share Bill", fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    // Beautiful Receipt Text Layout!
                    Text(
                        text = "🧾 Print Ticket Preview",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                        )
                    ) {
                        Box(modifier = Modifier.padding(16.dp)) {
                            val receiptText = viewModel.buildReceiptText(bill, items)
                            LazyColumn(modifier = Modifier.fillMaxSize()) {
                                item {
                                    Text(
                                        text = receiptText,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showPreview = false },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Back")
                        }

                        Button(
                            onClick = onDownload,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = "Download")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Download")
                        }
                    }
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("NEXT BILL", fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

@Composable
fun DailyHistoryDialog(
    bills: List<Bill>,
    allBillItems: List<BillItem>,
    viewModel: BillingViewModel,
    onDismiss: () -> Unit,
    onPrint: (Bill, List<BillItem>) -> Unit,
    onShare: (Bill, List<BillItem>) -> Unit,
    onDownload: (Bill, List<BillItem>) -> Unit
) {
    var selectedBillForPreview by remember { mutableStateOf<Bill?>(null) }

    if (selectedBillForPreview != null) {
        val billItems = allBillItems.filter { it.billId == selectedBillForPreview!!.id }
        InvoiceSuccessDialog(
            bill = selectedBillForPreview!!,
            items = billItems,
            viewModel = viewModel,
            onDismiss = { selectedBillForPreview = null },
            onPrint = { onPrint(selectedBillForPreview!!, billItems) },
            onShare = { onShare(selectedBillForPreview!!, billItems) },
            onDownload = { onDownload(selectedBillForPreview!!, billItems) }
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "📋 Daily Invoices",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                if (bills.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No invoices generated today yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(bills) { bill ->
                            val billItems = allBillItems.filter { it.billId == bill.id }
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedBillForPreview = bill }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(0.6f)) {
                                        Text(
                                            text = "Bill #${bill.id}",
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Text(
                                            text = java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault()).format(java.util.Date(bill.timestamp)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                        )
                                        Text(
                                            text = "Payment: ${bill.paymentMode}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (bill.paymentMode == "ONLINE") Color(0xFF0288D1) else Color(0xFF2E7D32)
                                        )
                                    }

                                    Column(
                                        horizontalAlignment = Alignment.End,
                                        modifier = Modifier.weight(0.4f)
                                    ) {
                                        Text(
                                            text = "₹${String.format("%.2f", bill.totalAmount)}",
                                            fontWeight = FontWeight.Black,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            IconButton(
                                                onClick = { selectedBillForPreview = bill },
                                                modifier = Modifier.size(26.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.Visibility,
                                                    contentDescription = "View",
                                                    modifier = Modifier.size(16.dp),
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            IconButton(
                                                onClick = { onDownload(bill, billItems) },
                                                modifier = Modifier.size(26.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.Download,
                                                    contentDescription = "Download",
                                                    modifier = Modifier.size(16.dp),
                                                    tint = MaterialTheme.colorScheme.secondary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Close")
                }
            }
        }
    }
}

@Composable
fun CustomNotesDialog(
    currentNotes: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var notesText by remember { mutableStateOf(currentNotes) }
    val quickModifiers = listOf("No Onion", "No Garlic", "Extra Cheese", "Less Spicy", "More Spicy", "Jain Style", "Parcel Packing")

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "📝 Customize Item",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                androidx.compose.material3.OutlinedTextField(
                    value = notesText,
                    onValueChange = { notesText = it },
                    label = { Text("Custom Request / Notes") },
                    placeholder = { Text("e.g. Extra spicy, parcel...") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Text(
                    text = "Quick Modifiers:",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(quickModifiers) { modifierName ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier.clickable {
                                if (notesText.isEmpty()) {
                                    notesText = modifierName
                                } else if (!notesText.contains(modifierName, ignoreCase = true)) {
                                    notesText += ", $modifierName"
                                }
                            }
                        ) {
                            Text(
                                text = modifierName,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onSave(notesText.trim())
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Text("Save")
                    }
                }
            }
        }
    }
}
