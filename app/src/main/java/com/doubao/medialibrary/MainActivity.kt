package com.doubao.medialibrary

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.view.WindowCompat
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ApiClient.init(this)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        setContent {
            MediaLibraryTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AppRoot()
                }
            }
        }
    }
}

@Composable
fun MediaLibraryTheme(content: @Composable () -> Unit) {
    val colors = darkColorScheme(
        primary = Color(0xFFE53935),
        onPrimary = Color.White,
        secondary = Color(0xFF58A6FF),
        background = Color(0xFF101114),
        surface = Color(0xFF17191D),
        surfaceVariant = Color(0xFF23262C),
        onBackground = Color(0xFFEDEDED),
        onSurface = Color(0xFFEDEDED),
        onSurfaceVariant = Color(0xFFB8BCC4)
    )
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
fun AppRoot() {
    var loggedIn by remember { mutableStateOf(ApiClient.isLoggedIn()) }
    if (!loggedIn) {
        LoginScreen(onLoggedIn = { loggedIn = true })
        return
    }
    val nav = rememberNavController()
    val open: (Int) -> Unit = { id -> nav.navigate("detail/$id") }
    NavHost(navController = nav, startDestination = "home") {
        composable("home") {
            HomeScreen(
                nav = nav,
                onLogout = {
                    ApiClient.logout(nav.context)
                    loggedIn = false
                }
            )
        }
        composable(
            "detail/{id}",
            arguments = listOf(navArgument("id") { type = NavType.IntType })
        ) { entry ->
            val id = entry.arguments?.getInt("id") ?: 0
            DetailScreen(
                mediaId = id,
                onBack = { nav.popBackStack() },
                onOpenMedia = { mid -> nav.navigate("detail/$mid") },
                onOpenActor = { name -> nav.navigate("actor/${Uri.encode(name)}") },
                onOpenGenre = { name -> nav.navigate("genre/${Uri.encode(name)}") }
            )
        }
        composable(
            "actors/{gender}",
            arguments = listOf(navArgument("gender") { type = NavType.StringType })
        ) { entry ->
            val gender = entry.arguments?.getString("gender") ?: ""
            ActorsScreen(
                initialGender = gender,
                onBack = { nav.popBackStack() },
                onOpenActor = { name -> nav.navigate("actor/${Uri.encode(name)}") }
            )
        }
        composable(
            "actor/{name}",
            arguments = listOf(navArgument("name") { type = NavType.StringType })
        ) { entry ->
            val name = entry.arguments?.getString("name") ?: ""
            ActorDetailScreen(
                actorName = name,
                onBack = { nav.popBackStack() },
                onOpen = open
            )
        }
        composable("genres") {
            GenresScreen(
                onBack = { nav.popBackStack() },
                onOpenGenre = { name -> nav.navigate("genre/${Uri.encode(name)}") }
            )
        }
        composable(
            "genre/{name}",
            arguments = listOf(navArgument("name") { type = NavType.StringType })
        ) { entry ->
            val name = entry.arguments?.getString("name") ?: ""
            GenreScreen(
                genre = name,
                onBack = { nav.popBackStack() },
                onOpen = open
            )
        }
        composable(
            "filtered/{filter}/{title}",
            arguments = listOf(
                navArgument("filter") { type = NavType.StringType },
                navArgument("title") { type = NavType.StringType }
            )
        ) { entry ->
            val filter = entry.arguments?.getString("filter") ?: ""
            val title = entry.arguments?.getString("title") ?: ""
            FilteredListScreen(
                filter = filter,
                title = title,
                onBack = { nav.popBackStack() },
                onOpen = open,
                onLogout = {
                    ApiClient.logout(nav.context)
                    loggedIn = false
                }
            )
        }
        composable(
            "deleted_history?q={q}",
            arguments = listOf(navArgument("q") {
                type = NavType.StringType
                defaultValue = ""
            })
        ) { entry ->
            val q = entry.arguments?.getString("q") ?: ""
            DeletedHistoryScreen(
                initialQuery = q,
                onBack = { nav.popBackStack() }
            )
        }
        composable("wishlist") {
            WishlistScreen(
                onBack = { nav.popBackStack() },
                onOpen = open
            )
        }
        composable("playlists") {
            PlaylistsScreen(
                onBack = { nav.popBackStack() },
                onOpenPlaylist = { pid -> nav.navigate("playlist/$pid") }
            )
        }
        composable(
            "playlist/{id}",
            arguments = listOf(navArgument("id") { type = NavType.IntType })
        ) { entry ->
            val id = entry.arguments?.getInt("id") ?: 0
            PlaylistDetailScreen(
                playlistId = id,
                onBack = { nav.popBackStack() },
                onOpen = open
            )
        }
        composable("random") {
            RandomScreen(
                onBack = { nav.popBackStack() },
                onOpen = open
            )
        }
    }
}

@Composable
private fun HomeScreen(nav: NavHostController, onLogout: () -> Unit) {
    var tab by remember { mutableStateOf(0) }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                NavigationBarItem(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    icon = { Icon(Icons.Filled.LibraryBooks, contentDescription = null) },
                    label = { Text("影视库") }
                )
                NavigationBarItem(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    icon = { Icon(Icons.Filled.MoreHoriz, contentDescription = null) },
                    label = { Text("更多") }
                )
                NavigationBarItem(
                    selected = tab == 2,
                    onClick = { tab = 2 },
                    icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                    label = { Text("设置") }
                )
            }
        }
    ) { pad ->
        val m = Modifier.padding(pad)
        when (tab) {
            0 -> LibraryScreen(
                modifier = m,
                onOpen = { id -> nav.navigate("detail/$id") },
                onLogout = onLogout,
                onOpenDeletedHistory = { q ->
                    nav.navigate("deleted_history?q=${Uri.encode(q)}")
                },
                onOpenWishlist = { nav.navigate("wishlist") }
            )
            1 -> MoreScreen(
                modifier = m,
                onNavigate = { route -> nav.navigate(route) }
            )
            else -> SettingsScreen(
                modifier = m,
                onLogout = onLogout
            )
        }
    }
}