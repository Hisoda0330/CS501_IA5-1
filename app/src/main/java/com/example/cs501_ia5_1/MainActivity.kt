package com.example.cs501_ia5_1
// MainActivity.kt
// Compose Recipes – 3‑Screen Navigation App
// Requirements covered:
// • 3 screens: Home (LazyColumn), Detail (args), Add Recipe (form)
// • NavHostController + NavHost + sealed Routes
// • navigate(route + "/{id}") and read via backStackEntry
// • popUpTo() to control stack when adding (remove Add from stack, return to Home)
// • launchSingleTop to prevent duplicate destinations
// • Scaffold with BottomNavigation for Home, Add, Settings
// • In‑memory persistence via ViewModel
// • Documentation at bottom: how AI was used + where navigation was misunderstood


import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.saveable.rememberSaveable

// ---------------------------
// Data & ViewModel
// ---------------------------

data class Recipe(
    val id: Int,
    val title: String,
    val ingredients: List<String>,
    val steps: List<String>
)

class RecipesViewModel : ViewModel() {
    private var nextId = 3

    // In‑memory persistence (process‑lifetime while app is alive)
    var recipes by mutableStateOf(
        listOf(
            Recipe(1, "Simple Pasta", listOf("Pasta", "Olive oil", "Garlic", "Salt"), listOf("Boil pasta", "Sauté garlic", "Mix & season")),
            Recipe(2, "Avocado Toast", listOf("Bread", "Avocado", "Lemon", "Salt", "Pepper"), listOf("Toast bread", "Mash avocado", "Assemble & season"))
        )
    )
        private set

    fun addRecipe(title: String, ingredients: String, steps: String): Int {
        val recipe = Recipe(
            id = nextId++,
            title = title.ifBlank { "Untitled" },
            ingredients = ingredients.lines().filter { it.isNotBlank() },
            steps = steps.lines().filter { it.isNotBlank() }
        )
        recipes = recipes + recipe
        return recipe.id
    }

    fun getRecipe(id: Int): Recipe? = recipes.firstOrNull { it.id == id }
}

// ---------------------------
// Navigation
// ---------------------------
sealed class Routes(val route: String, val label: String) {
    data object Home : Routes("home", "Home")
    data object Add : Routes("add", "Add")
    data object Settings : Routes("settings", "Settings")
    data object Detail : Routes("detail", "Detail") // detail/{id}
}

@OptIn(ExperimentalMaterial3Api::class)
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val navController = rememberNavController()
            val vm: RecipesViewModel = viewModel()

            MaterialTheme {
                Scaffold(
                    bottomBar = {
                        BottomNavBar(navController)
                    }
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = Routes.Home.route,
                        modifier = Modifier.padding(innerPadding)
                    ) {
                        composable(Routes.Home.route) {
                            HomeScreen(vm, onOpen = { id ->
                                // navigate(route + "/{id}") pattern
                                navController.navigate(Routes.Detail.route + "/$id") {
                                    launchSingleTop = true
                                }
                            })
                        }
                        composable(Routes.Add.route) {
                            AddRecipeScreen(
                                onAdd = { title, ingredients, steps ->
                                    val id = vm.addRecipe(title, ingredients, steps)
                                    // After adding, go straight to Detail and remove Add from backstack
                                    navController.navigate(Routes.Detail.route + "/$id") {
                                        // Prevent building a tall stack if user hits Add repeatedly
                                        launchSingleTop = true
                                        // Pop up to Home so Add isn't kept on stack
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        restoreState = true
                                    }
                                }
                            )
                        }
                        composable(Routes.Settings.route) {
                            SettingsScreen()
                        }
                        composable(
                            route = Routes.Detail.route + "/{id}"
                        ) { backStackEntry ->
                            val idArg = backStackEntry.arguments?.getString("id")
                            val id = idArg?.toIntOrNull()
                            val recipe = id?.let { vm.getRecipe(it) }
                            if (recipe == null) {
                                MissingRecipeScreen(idArg)
                            } else {
                                DetailScreen(recipe)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------
// Bottom Navigation
// ---------------------------
@Composable
fun BottomNavBar(navController: NavHostController) {
    val items = listOf(Routes.Home, Routes.Add, Routes.Settings)
    NavigationBar {
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = navBackStackEntry?.destination?.route
        items.forEach { route ->
            val selected = currentRoute?.startsWith(route.route) == true
            NavigationBarItem(
                selected = selected,
                onClick = {
                    // launchSingleTop to avoid multiple copies of the same destination
                    navController.navigate(route.route) {
                        launchSingleTop = true
                        // Pop up to start destination to keep a single instance of Home in stack
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        // Restore state when reselecting a tab
                        restoreState = true
                    }
                },
                label = { Text(route.label) },
                icon = { Icon(
                    imageVector = when (route) {
                        Routes.Home -> Icons.Default.Home
                        Routes.Add -> Icons.Default.Add
                        Routes.Settings -> Icons.Default.Settings
                        else -> Icons.Default.Home
                    },
                    contentDescription = route.label
                ) }
            )
        }
    }
}

// Simple built‑in icons


// ---------------------------
// Screens
// ---------------------------
@Composable
fun HomeScreen(vm: RecipesViewModel, onOpen: (Int) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Text(
            text = "Recipes",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(16.dp)
        )
        LazyColumn(Modifier.fillMaxSize()) {
            items(vm.recipes) { recipe ->
                RecipeRow(recipe = recipe, onClick = { onOpen(recipe.id) })
                Divider()
            }
        }
    }
}

@Composable
fun RecipeRow(recipe: Recipe, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = recipe.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${recipe.ingredients.size} ingredients • ${recipe.steps.size} steps",
                style = MaterialTheme.typography.bodyMedium
            )
        }
        Icon(imageVector = Icons.Default.Home, contentDescription = null, modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
fun DetailScreen(recipe: Recipe) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text(recipe.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        Text("Ingredients", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        recipe.ingredients.forEachIndexed { idx, ing ->
            Text("• ${idx + 1}. $ing", style = MaterialTheme.typography.bodyLarge)
        }
        Spacer(Modifier.height(16.dp))
        Text("Steps", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        recipe.steps.forEachIndexed { idx, step ->
            Text("${idx + 1}. $step", style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
fun MissingRecipeScreen(idArg: String?) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("Recipe not found for id=$idArg")
    }
}

@Composable
fun AddRecipeScreen(onAdd: (String, String, String) -> Unit) {
    var title by rememberSaveable { mutableStateOf("") }
    var ingredients by rememberSaveable { mutableStateOf("") }
    var steps by rememberSaveable { mutableStateOf("") }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Add Recipe", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Title") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = ingredients,
            onValueChange = { ingredients = it },
            label = { Text("Ingredients (one per line)") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 4
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = steps,
            onValueChange = { steps = it },
            label = { Text("Steps (one per line)") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 4
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { onAdd(title, ingredients, steps) },
            modifier = Modifier.align(Alignment.End)
        ) {
            Text("Save & View")
        }
    }
}

@Composable
fun SettingsScreen() {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text("Placeholder settings screen.")
    }
}



/*
How AI was used (where and how):
I asked Chat  to generate an activity Jetpack Compose app with 3 screens (Home, Detail, Add), using NavHostController, a sealed Routes class, route arguments (detail/{id}), BottomNavigation, and controlled back stack (popUpTo + launchSingleTop), persisting recipes in a ViewModel.
AI Produced the initial scaffold: Routes, NavHost, screens, and in‑memory state. It also wrote the navigation calls for opening Detail from Home and for transitioning from Add → Detail.
I then requested fixes for missing imports/dependencies when Android Studio reported unresolved references (navigation‑compose, lifecycle‑viewmodel‑compose, runtime‑saveable). The assistant supplied the exact Gradle lines and imports.

Where AI misunderstood or can easily misunderstand navigation (and what I changed):

There is a Bottom tab re‑selection duplication and it risk to navigate to the same tab repeatedly without launchSingleTop + popUpTo(startDestination) stacks duplicates of the same screen.
And i fixed with in BottomNav onClick, call navigate(route) { launchSingleTop = true; popUpTo(graph.findStartDestination().id) { saveState = true }; restoreState = true }.
I see that there is a common pattern to Add → navigate(Home) → navigate(Detail), which leaves Add in the back stack; pressing Back returns to Add unexpectedly.
So After saving, we need to navigate directly to Detail with popUpTo(startDestination) to drop Add from the stack, keeping Back behavior predictable (Detail → Home).
Also there is Missing artifacts (non‑navigation but surfaced during nav wiring). So i use runtime‑saveable for rememberSaveable, lifecycle‑viewmodel‑compose for viewModel(), navigation‑compose
for NavHost/composable. The assistant provided the exact Gradle lines.

*/

