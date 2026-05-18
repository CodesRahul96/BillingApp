package com.snackcenter.pos.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.snackcenter.pos.ui.BillingViewModel
import java.util.Calendar

data class TopItemSummary(
    val name: String,
    val quantitySold: Int,
    val relativePercentage: Float
)

@Composable
fun AnalyticsScreen(viewModel: BillingViewModel) {
    val todayBills by viewModel.todayBills.collectAsState()
    val todayBillItems by viewModel.todayBillItems.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current

    var showResetDialog by remember { mutableStateOf(false) }

    // 1. Math Aggregation (Done entirely offline in Kotlin, sub-ms speed)
    val totalSales = todayBills.sumOf { it.totalAmount }
    val cashCollected = todayBills.filter { it.paymentMode == "CASH" }.sumOf { it.totalAmount }
    val onlineCollected = todayBills.filter { it.paymentMode == "ONLINE" }.sumOf { it.totalAmount }
    val billCount = todayBills.size

    // Calculate Top 5 Snacks
    val topItems = todayBillItems
        .groupBy { it.itemName }
        .mapValues { entry -> entry.value.sumOf { it.quantity } }
        .toList()
        .sortedByDescending { it.second }
        .take(5)

    val maxQuantity = if (topItems.isNotEmpty()) topItems.first().second else 1
    val topItemsSummarized = topItems.map { pair ->
        TopItemSummary(
            name = pair.first,
            quantitySold = pair.second,
            relativePercentage = pair.second.toFloat() / maxQuantity.toFloat()
        )
    }

    // Calculate hourly bins
    val hourlyData = remember(todayBills) {
        val hourlyMap = IntArray(24) { 0 }
        val calendar = Calendar.getInstance()
        for (bill in todayBills) {
            calendar.timeInMillis = bill.timestamp
            val hour = calendar.get(Calendar.HOUR_OF_DAY)
            if (hour in 0..23) {
                hourlyMap[hour] = hourlyMap[hour] + bill.totalAmount.toInt()
            }
        }
        
        val list = mutableListOf<Pair<Int, Int>>()
        // Find a reasonable range of active hours to display
        val activeHours = mutableListOf<Int>()
        for (h in 0..23) {
            if (hourlyMap[h] > 0) activeHours.add(h)
        }

        if (activeHours.isEmpty()) {
            // Default business hours
            listOf(Pair(10, 0), Pair(12, 0), Pair(14, 0), Pair(16, 0), Pair(18, 0))
        } else {
            val minHour = (activeHours.minOrNull() ?: 10).coerceAtLeast(0)
            val maxHour = (activeHours.maxOrNull() ?: 18).coerceAtMost(23)
            
            // Generate list containing at least a few hours span
            for (h in minHour..maxHour) {
                list.add(Pair(h, hourlyMap[h]))
            }
            if (list.size < 4) {
                // Ensure at least 4 bars
                val paddingList = list.toMutableList()
                var currentVal = maxHour + 1
                while (paddingList.size < 4 && currentVal < 24) {
                    paddingList.add(Pair(currentVal, hourlyMap[currentVal]))
                    currentVal++
                }
                paddingList
            } else {
                list
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        // Dashboard title
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Daily Sales Analytics",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "End-Of-Day Summary Report",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Large Total Revenue Widget
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.05f)
                            )
                        )
                    )
                    .padding(20.dp)
            ) {
                Column {
                    Text(
                        text = "TOTAL SALES TODAY",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "₹${String.format("%.2f", totalSales)}",
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 38.sp),
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Invoices Issued: $billCount",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                        Text(
                            text = "100% Offline-Verified",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF2E7D32),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Action controls (CSV Export and Reset Day side-by-side)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { viewModel.exportSalesReportToCsv(context) },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text("📥 EXPORT CSV REPORT", fontWeight = FontWeight.Black)
            }

            if (todayBills.isNotEmpty()) {
                Button(
                    onClick = { showResetDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.8f)),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Text("Reset Day", fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Donut Split Chart Widget
        PaymentModeDonutChart(cashAmount = cashCollected, onlineAmount = onlineCollected)

        Spacer(modifier = Modifier.height(16.dp))

        // Hourly Sales Trend Chart Widget
        HourlySalesBarChart(hourlyData = hourlyData)

        Spacer(modifier = Modifier.height(24.dp))

        // Top 5 Best Sellers leaderboard
        Text(
            text = "🔥 Top 5 Best Selling Items Today",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        if (topItemsSummarized.isEmpty()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f))
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = "No Sales data yet",
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Processed orders will appear here dynamically!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                topItemsSummarized.forEachIndexed { index, item ->
                    TopItemRow(index = index + 1, itemSummary = item)
                }
            }
        }
        
        Spacer(modifier = Modifier.height(24.dp))
    }

    // Reset day validation popup
    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset Daily Reports?", fontWeight = FontWeight.Bold) },
            text = { Text("Warning! This will clear all transactions logged today from this device. This operation is permanent.") },
            confirmButton = {
                Button(
                    onClick = {
                        showResetDialog = false
                        viewModel.clearAllSalesData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Clear All", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showResetDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun PaymentModeDonutChart(
    cashAmount: Double,
    onlineAmount: Double,
    modifier: Modifier = Modifier
) {
    val total = cashAmount + onlineAmount
    val cashPercentage = if (total > 0) (cashAmount / total * 100).toFloat() else 0f
    val onlinePercentage = if (total > 0) (onlineAmount / total * 100).toFloat() else 0f

    val cashColor = Color(0xFF2E7D32) // Soft Cash Green
    val onlineColor = Color(0xFF0288D1) // Bright UPI Blue
    val emptyColor = MaterialTheme.colorScheme.surfaceVariant

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "📊 Payment Split Distribution",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                // Donut Canvas
                Box(
                    modifier = Modifier.size(110.dp),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 12.dp.toPx()
                        
                        if (total == 0.0) {
                            drawArc(
                                color = emptyColor,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokeWidth)
                            )
                        } else {
                            val cashSweep = (cashPercentage / 100f) * 360f
                            val onlineSweep = (onlinePercentage / 100f) * 360f

                            // Draw Cash Sweep arc
                            drawArc(
                                color = cashColor,
                                startAngle = -90f,
                                sweepAngle = cashSweep,
                                useCenter = false,
                                style = androidx.compose.ui.graphics.drawscope.Stroke(
                                    width = strokeWidth,
                                    cap = androidx.compose.ui.graphics.StrokeCap.Round
                                )
                            )

                            // Draw Online Sweep arc
                            drawArc(
                                color = onlineColor,
                                startAngle = -90f + cashSweep,
                                sweepAngle = onlineSweep,
                                useCenter = false,
                                style = androidx.compose.ui.graphics.drawscope.Stroke(
                                    width = strokeWidth,
                                    cap = androidx.compose.ui.graphics.StrokeCap.Round
                                )
                            )
                        }
                    }
                    
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (total > 0) "${onlinePercentage.toInt()}%" else "0%",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            color = onlineColor
                        )
                        Text(
                            text = "UPI Mode",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        )
                    }
                }

                // Legend Column
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Cash Legend Row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(cashColor)
                        )
                        Column {
                            Text(
                                text = "Physical Cash (${cashPercentage.toInt()}%)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "₹${String.format("%.1f", cashAmount)}",
                                fontSize = 11.sp,
                                color = cashColor,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }

                    // Online Legend Row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(onlineColor)
                        )
                        Column {
                            Text(
                                text = "UPI & Digital (${onlinePercentage.toInt()}%)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "₹${String.format("%.1f", onlineAmount)}",
                                fontSize = 11.sp,
                                color = onlineColor,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HourlySalesBarChart(
    hourlyData: List<Pair<Int, Int>>,
    modifier: Modifier = Modifier
) {
    val maxSales = hourlyData.maxOf { it.second }.toFloat().coerceAtLeast(100f)
    val barColor = MaterialTheme.colorScheme.primary

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "⏰ Hourly Sales Trend Today",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(16.dp))

            androidx.compose.foundation.Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
            ) {
                val canvasWidth = size.width
                val canvasHeight = size.height
                val barWidth = 28.dp.toPx()
                val spacing = (canvasWidth - (barWidth * hourlyData.size)) / (hourlyData.size + 1).coerceAtLeast(1)

                hourlyData.forEachIndexed { index, pair ->
                    val x = spacing + index * (barWidth + spacing)
                    val barHeight = (pair.second / maxSales) * (canvasHeight - 16.dp.toPx())
                    val y = canvasHeight - barHeight

                    // Draw vertical bar with beautiful rounded corners at top
                    drawRoundRect(
                        color = barColor.copy(alpha = 0.85f),
                        topLeft = androidx.compose.ui.geometry.Offset(x, y),
                        size = androidx.compose.ui.geometry.Size(barWidth, barHeight.coerceAtLeast(4f)),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(8.dp))

            // Robust inline Hour Labels aligned with columns
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                hourlyData.forEach { pair ->
                    val hourStr = when {
                        pair.first == 12 -> "12PM"
                        pair.first > 12 -> "${pair.first - 12}PM"
                        pair.first == 0 -> "12AM"
                        else -> "${pair.first}AM"
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = hourStr,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        )
                        Text(
                            text = "₹${pair.second}",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TopItemRow(
    index: Int,
    itemSummary: TopItemSummary
) {
    val barColor = when (index) {
        1 -> Color(0xFFFF8F00) // Amber (1st)
        2 -> Color(0xFF4CAF50) // Green (2nd)
        3 -> Color(0xFF0288D1) // Blue (3rd)
        else -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "#$index",
                    fontWeight = FontWeight.Black,
                    style = MaterialTheme.typography.titleMedium,
                    color = barColor,
                    modifier = Modifier.width(32.dp)
                )
                Text(
                    text = itemSummary.name,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = "${itemSummary.quantitySold} Sold",
                fontWeight = FontWeight.Black,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(modifier = Modifier.height(4.dp))

        // Leaderboard proportional visual bar
        LinearProgressIndicator(
            progress = { itemSummary.relativePercentage },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = barColor,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    }
}
