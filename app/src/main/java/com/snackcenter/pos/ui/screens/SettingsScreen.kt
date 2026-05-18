package com.snackcenter.pos.ui.screens

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snackcenter.pos.data.Bill
import com.snackcenter.pos.data.BillItem
import com.snackcenter.pos.data.ShopSettings
import com.snackcenter.pos.ui.BillingViewModel

@Composable
fun SettingsScreen(viewModel: BillingViewModel) {
    val context = LocalContext.current
    val currentSettings by viewModel.shopSettings.collectAsState()
    val bluetoothDevices by viewModel.pairedDevices.collectAsState()

    var shopName by remember(currentSettings) { mutableStateOf(currentSettings.shopName) }
    var phoneNumber by remember(currentSettings) { mutableStateOf(currentSettings.phoneNumber) }
    var upiId by remember(currentSettings) { mutableStateOf(currentSettings.upiId) }
    var paperSize by remember(currentSettings) { mutableStateOf(currentSettings.printerPaperSize) }
    var macAddress by remember(currentSettings) { mutableStateOf(currentSettings.printerMacAddress) }
    var receiptTheme by remember(currentSettings) { mutableStateOf(currentSettings.receiptTheme) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "App & Hardware Settings",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Configure Shop Profile & Bluetooth POS Printers",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
        )

        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Shop Profile Settings Panel
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "🧾 SHOP RECEIPT DETAILS",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        OutlinedTextField(
                            value = shopName,
                            onValueChange = { shopName = it },
                            label = { Text("Shop Display Name") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = phoneNumber,
                            onValueChange = { phoneNumber = it },
                            label = { Text("Phone Number") },
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = upiId,
                            onValueChange = { upiId = it },
                            label = { Text("UPI VPA ID (e.g. shop@okaxis)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // 2. Hardware Thermal Printer Settings Panel
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "🖨️ BLUETOOTH THERMAL PRINTER",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        // Paper Width Sizing Choice
                        Text(
                            text = "Paper Width Sizing:",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = paperSize == 58,
                                    onClick = { paperSize = 58 }
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("58mm (2-inch)", fontSize = 14.sp)
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = paperSize == 80,
                                    onClick = { paperSize = 80 }
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("80mm (3-inch)", fontSize = 14.sp)
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))

                        // Receipt Print Theme Choice
                        Text(
                            text = "Receipt Print Theme:",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = receiptTheme == "CLASSIC",
                                    onClick = { receiptTheme = "CLASSIC" }
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Minimalist Classic (Traditional Clean)", fontSize = 14.sp)
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = receiptTheme == "VIBRANT",
                                    onClick = { receiptTheme = "VIBRANT" }
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Vibrant Detail (With Emojis & Dividers)", fontSize = 14.sp)
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = receiptTheme == "ECO",
                                    onClick = { receiptTheme = "ECO" }
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Compact Eco (Short Lines - Saves Paper)", fontSize = 14.sp)
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))

                        // Selection of paired devices list
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Paired Bluetooth Targets:",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            IconButton(onClick = { viewModel.refreshBluetoothDevices() }) {
                                Icon(Icons.Default.Bluetooth, contentDescription = "Scan Bluetooth")
                            }
                        }

                        if (bluetoothDevices.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                                    .padding(12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No Paired Devices Found.\nPair your device in Linux/Android settings first!",
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                                )
                            }
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                bluetoothDevices.forEach { device ->
                                    val isSelected = device.address == macAddress
                                    val rowBg = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent

                                    @Suppress("MissingPermission")
                                    val displayName = device.name ?: "Unknown POS Device"

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(rowBg)
                                            .clickable { macAddress = device.address }
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = displayName,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                fontSize = 14.sp
                                            )
                                            Text(
                                                text = device.address,
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                            )
                                        }
                                        if (isSelected) {
                                            Text(
                                                text = "Connected Target",
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Black,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Test Print Diagnostic Button
                        if (macAddress.isNotEmpty()) {
                            Button(
                                onClick = {
                                    val testBill = Bill(
                                        id = 9999,
                                        totalAmount = 0.0,
                                        paymentMode = "CASH",
                                        amountPaid = 0.0,
                                        amountChange = 0.0
                                    )
                                    val testItems = listOf(
                                        BillItem(
                                            id = 0,
                                            billId = 0,
                                            itemName = "Hardware POS Sync OK",
                                            quantity = 1,
                                            pricePerUnit = 0.0
                                        )
                                    )
                                    viewModel.triggerPrint(testBill, testItems)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Print, contentDescription = "Test Print")
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Test Connection Print", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // 3. User Interface Theme Mode Selection Card
            item {
                val themeMode by viewModel.themeMode.collectAsState()
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "🎨 APPLICATION THEME MODE",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Text(
                            text = "Select your preferred visual style for Shivmalhar POS:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val themes = listOf(
                                Triple("SYSTEM", "System Default", "💻"),
                                Triple("LIGHT", "Light Theme", "☀️"),
                                Triple("DARK", "Dark Theme", "🌙")
                            )

                            themes.forEach { (modeCode, modeLabel, emoji) ->
                                val isSelected = themeMode == modeCode
                                Card(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 4.dp)
                                        .clickable {
                                            viewModel.setThemeMode(modeCode)
                                        },
                                    shape = RoundedCornerShape(8.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        }
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 12.dp, horizontal = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(text = emoji, fontSize = 20.sp)
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = modeLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Save All Configuration Settings Trigger Action
        Button(
            onClick = {
                val updated = ShopSettings(
                    id = 1,
                    shopName = shopName.ifEmpty { "Snack POS" },
                    phoneNumber = phoneNumber.ifEmpty { "+91 00000 00000" },
                    upiId = upiId.ifEmpty { "merchant@upi" },
                    printerPaperSize = paperSize,
                    printerMacAddress = macAddress,
                    receiptTheme = receiptTheme
                )
                viewModel.updateShopSettings(updated)
                Toast.makeText(context, "POS settings updated successfully!", Toast.LENGTH_SHORT).show()
            },
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("SAVE CONFIGURATION", fontWeight = FontWeight.Black)
        }
    }
}
