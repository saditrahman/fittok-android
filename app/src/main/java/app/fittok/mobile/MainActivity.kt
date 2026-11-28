package app.fittok.mobile

import android.os.Bundle
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage

private val Ink = Color(0xFF17231F)
private val Muted = Color(0xFF718079)
private val Cream = Color(0xFFF7F8F2)
private val Lime = Color(0xFFD5F45B)
private val Mint = Color(0xFFE2F4E9)
private val Coral = Color(0xFFFF765E)
private val FitTokColors = lightColorScheme(
    primary = Ink,
    onPrimary = Color.White,
    primaryContainer = Lime,
    onPrimaryContainer = Ink,
    secondary = Lime,
    onSecondary = Ink,
    secondaryContainer = Mint,
    onSecondaryContainer = Ink,
    background = Cream,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Mint,
    onSurfaceVariant = Muted,
    outline = Color(0xFFDDE7DF)
)

data class FoodEntry(val id: Int, val meal: String, val name: String, val calories: Int, val protein: Int, val imageUrl: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { FitTokApp() }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun FitTokApp() {
    var selectedTab by remember { mutableIntStateOf(0) }
    val entries = remember { mutableStateListOf(
        FoodEntry(1, "Breakfast", "Avocado toast", 320, 9, "https://images.unsplash.com/photo-1541519227354-08fa5d50c44d?auto=format&fit=crop&w=600&q=85"),
        FoodEntry(2, "Breakfast", "Berry yoghurt bowl", 280, 14, "https://images.unsplash.com/photo-1488477181946-6428a0291777?auto=format&fit=crop&w=600&q=85"),
        FoodEntry(3, "Lunch", "Salmon greens", 460, 32, "https://images.unsplash.com/photo-1467003909585-2f8a72700288?auto=format&fit=crop&w=600&q=85")
    ) }
    MaterialTheme(colorScheme = FitTokColors) {
        Scaffold(
            containerColor = Cream,
            topBar = { TopAppBar(title = { Text("FitTok", fontWeight = FontWeight.Bold, fontSize = 22.sp) }, colors = TopAppBarDefaults.topAppBarColors(containerColor = Cream)) },
            bottomBar = { NavigationBar(containerColor = Color.White) {
                NavigationBarItem(selected = selectedTab == 0, onClick = { selectedTab = 0 }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("Home") })
                NavigationBarItem(selected = selectedTab == 1, onClick = { selectedTab = 1 }, icon = { Icon(Icons.Default.Restaurant, null) }, label = { Text("Calories") })
                NavigationBarItem(selected = selectedTab == 2, onClick = { selectedTab = 2 }, icon = { Icon(Icons.Default.PersonOutline, null) }, label = { Text("Profile") })
            } }
        ) { padding ->
            when (selectedTab) {
                0 -> HomeScreen(padding, onCalories = { selectedTab = 1 })
                1 -> CaloriesScreen(padding, entries, onAdd = { entries.add(FoodEntry(entries.size + 10, "Snacks", "Peanut butter apple", 190, 6, "https://images.unsplash.com/photo-1568702846914-96b305d2aaeb?auto=format&fit=crop&w=600&q=85")) }, onDelete = { id -> entries.removeAll { it.id == id } })
                else -> ProfileScreen(padding)
            }
        }
    }
}

@Composable
private fun HomeScreen(padding: PaddingValues, onCalories: () -> Unit) {
    LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = padding.calculateTopPadding() + 16.dp, bottom = padding.calculateBottomPadding() + 24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        item { Text("Good morning, Sam", color = Muted, fontSize = 14.sp); Text("Ready to feel good?", color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Bold) }
        item { Card(colors = CardDefaults.cardColors(containerColor = Lime), shape = RoundedCornerShape(22.dp)) { Column(Modifier.padding(20.dp)) { Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.LocalFireDepartment, null, tint = Coral); Spacer(Modifier.width(8.dp)); Text("7 day streak", fontWeight = FontWeight.Bold) }; Spacer(Modifier.height(12.dp)); Text("Keep your momentum going.", fontSize = 20.sp, fontWeight = FontWeight.Bold); Text("A little movement counts today.", color = Ink.copy(alpha = .65f), modifier = Modifier.padding(top = 4.dp)) } } }
        item { Text("Your focus today", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
        item { Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) { Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(52.dp).clip(CircleShape).background(Mint), contentAlignment = Alignment.Center) { Text("⚡", fontSize = 24.sp) }; Column(Modifier.weight(1f).padding(horizontal = 12.dp)) { Text("10 min full body", fontWeight = FontWeight.Bold); Text("Quick workout · Beginner", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp)) }; Text("Start", color = Ink, fontWeight = FontWeight.Bold) } } }
        item { Button(onClick = onCalories, colors = ButtonDefaults.buttonColors(containerColor = Ink), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Restaurant, null); Spacer(Modifier.width(8.dp)); Text("Log today’s food") } }
    }
}

@Composable
private fun CaloriesScreen(padding: PaddingValues, entries: List<FoodEntry>, onAdd: () -> Unit, onDelete: (Int) -> Unit) {
    val total = entries.sumOf { it.calories }
    val goal = 2000
    LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = padding.calculateTopPadding() + 12.dp, bottom = padding.calculateBottomPadding() + 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) { Column { Text("Nutrition", color = Muted, fontSize = 14.sp); Text("Today", color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Bold) }; Text(LocalDate.now().format(DateTimeFormatter.ofPattern("d MMM")), color = Muted, fontSize = 13.sp) } }
        item { CalorieSummary(total, goal) }
        item { Button(onClick = onAdd, colors = ButtonDefaults.buttonColors(containerColor = Ink), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Add, null); Spacer(Modifier.width(8.dp)); Text("Add food") } }
        listOf("Breakfast", "Lunch", "Dinner", "Snacks").forEach { meal ->
            val mealEntries = entries.filter { it.meal == meal }
            if (mealEntries.isNotEmpty()) item { MealSection(meal, mealEntries, onDelete) }
        }
    }
}

@Composable
private fun CalorieSummary(total: Int, goal: Int) {
    val progress = (total.toFloat() / goal).coerceIn(0f, 1f)
    Card(colors = CardDefaults.cardColors(containerColor = Mint), shape = RoundedCornerShape(22.dp)) { Column(Modifier.padding(20.dp)) { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { Column { Text("Calories eaten", color = Muted, fontSize = 13.sp); Text("$total", fontSize = 38.sp, fontWeight = FontWeight.Bold, color = Ink); Text("of $goal kcal goal", color = Muted, fontSize = 12.sp) }; Box(Modifier.size(86.dp).clip(CircleShape).background(Cream), contentAlignment = Alignment.Center) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Text("${(progress * 100).toInt()}%", fontWeight = FontWeight.Bold, fontSize = 20.sp); Text("logged", color = Muted, fontSize = 10.sp) } } }; Spacer(Modifier.height(18.dp)); Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(Color.White)) { Box(Modifier.fillMaxWidth(progress).height(10.dp).clip(CircleShape).background(Lime)) }; Text("${goal - total} kcal remaining", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) } }
}

@Composable
private fun MealSection(title: String, entries: List<FoodEntry>, onDelete: (Int) -> Unit) {
    Column { Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) { Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp); Text("${entries.sumOf { it.calories }} kcal", color = Muted, fontSize = 13.sp) }; entries.forEach { entry -> FoodCard(entry, onDelete) } }
}

@Composable
private fun FoodCard(entry: FoodEntry, onDelete: (Int) -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(16.dp), modifier = Modifier.padding(bottom = 9.dp)) { Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) { SubcomposeAsyncImage(model = entry.imageUrl, contentDescription = entry.name, contentScale = ContentScale.Crop, loading = { FoodImageFallback() }, error = { FoodImageFallback() }, modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp))); Column(Modifier.weight(1f).padding(horizontal = 12.dp)) { Text(entry.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis); Text("${entry.calories} kcal · ${entry.protein}g protein", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp)) }; IconButton(onClick = { onDelete(entry.id) }) { Icon(Icons.Default.DeleteOutline, contentDescription = "Remove ${entry.name}", tint = Muted) } } }
}

@Composable
private fun FoodImageFallback() {
    Box(Modifier.fillMaxSize().background(Mint), contentAlignment = Alignment.Center) { Text("🥗", fontSize = 23.sp) }
}

@Composable
private fun ProfileScreen(padding: PaddingValues) { Column(Modifier.fillMaxSize().padding(padding).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) { Box(Modifier.size(86.dp).clip(CircleShape).background(Coral), contentAlignment = Alignment.Center) { Text("S", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = Color.White) }; Text("Sam", fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp)); Text("Your FitTok profile is coming next.", color = Muted, modifier = Modifier.padding(top = 8.dp)) } }
