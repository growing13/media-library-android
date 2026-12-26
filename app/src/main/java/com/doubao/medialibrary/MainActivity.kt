package com.doubao.medialibrary

import android.app.Activity
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
        primary = AppColors.Primary,
        onPrimary = AppColors.OnPrimary,
        secondary = AppColors.Primary,
        onSecondary = AppColors.OnPrimary,
        background = AppColors.Bg,
        surface = AppColors.Surface,
        surfaceVariant = AppColors.Surface2,
        onBackground = AppColors.TextPrimary,
        onSurface = AppColors.TextPrimary,
        onSurfaceVariant = AppColors.TextSecondary,
        outline = AppColors.Outline,
        error = AppColors.Danger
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
    // 底部 tab 和两个列表页的状态都提升到 AppRoot：进详情页、切 tab 再回来都不丢
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val libraryState = remember { LibraryUiState() }
    val libraryGridState = rememberLazyGridState()
    val libraryListState = rememberLazyListState()
    val searchState = remember { LibraryUiState() }
    val searchGridState = rememberLazyGridState()
    val searchListState = rememberLazyListState()
    var searchAutoFocus by remember { mutableStateOf(false) }
    val open: (Int) -> Unit = { id -> nav.navigate("detail/$id") }
    NavHost(navController = nav, startDestination = "home") {
        composable("home") {
            HomeScreen(
                nav = nav,
                tab = tab,
                onTabChange = { tab = it },
                onRequestSearchFocus = { searchAutoFocus = true },
                libraryState = libraryState,
                libraryGridState = libraryGridState,
                libraryListState = libraryListState,
                searchState = searchState,
                searchGridState = searchGridState,
                searchListState = searchListState,
                searchAutoFocus = searchAutoFocus,
                onSearchAutoFocusConsumed = { searchAutoFocus = false },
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

private data class TabSpec(val label: String, val icon: ImageVector)

private val HOME_TABS = listOf(
    TabSpec("首页", Icons.Filled.Home),
    TabSpec("搜索", Icons.Filled.Search),
    TabSpec("发现", Icons.Filled.Explore),
    TabSpec("更多", Icons.Filled.MoreHoriz),
    TabSpec("设置", Icons.Filled.Settings)
)

@Composable
private fun HomeScreen(
    nav: NavHostController,
    tab: Int,
    onTabChange: (Int) -> Unit,
    onRequestSearchFocus: () -> Unit,
    libraryState: LibraryUiState,
    libraryGridState: LazyGridState,
    libraryListState: LazyListState,
    searchState: LibraryUiState,
    searchGridState: LazyGridState,
    searchListState: LazyListState,
    searchAutoFocus: Boolean,
    onSearchAutoFocusConsumed: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    var lastBackAt by remember { mutableStateOf(0L) }

    BackHandler(enabled = tab != 0) { onTabChange(0) }
    BackHandler(enabled = tab == 0) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastBackAt <= 2000) {
            (context as? Activity)?.finish()
        } else {
            lastBackAt = now
            Toast.makeText(context, "再按一次退出应用", Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        containerColor = AppColors.Bg,
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AppColors.Surface)
                    .navigationBarsPadding()
                    .height(58.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HOME_TABS.forEachIndexed { index, spec ->
                    val selected = tab == index
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clickable {
                                if (index == 1 && tab != 1) onRequestSearchFocus()
                                onTabChange(index)
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            spec.icon,
                            contentDescription = spec.label,
                            tint = if (selected) AppColors.Primary else AppColors.TextSecondary,
                            modifier = Modifier.size(23.dp)
                        )
                        Text(
                            spec.label,
                            color = if (selected) AppColors.Primary else AppColors.TextSecondary,
                            fontSize = 10.5.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
            }
        }
    ) { pad ->
        val m = Modifier.padding(pad)
        when (tab) {
            0 -> LibraryScreen(
                state = libraryState,
                gridState = libraryGridState,
                listState = libraryListState,
                modifier = m,
                onOpen = { id -> nav.navigate("detail/$id") },
                onLogout = onLogout,
                onOpenDeletedHistory = { q ->
                    nav.navigate("deleted_history?q=${Uri.encode(q)}")
                },
                onOpenWishlist = { nav.navigate("wishlist") }
            )
            1 -> SearchScreen(
                state = searchState,
                gridState = searchGridState,
                listState = searchListState,
                modifier = m,
                autoFocus = searchAutoFocus,
                onAutoFocusConsumed = onSearchAutoFocusConsumed,
                onOpen = { id -> nav.navigate("detail/$id") },
                onLogout = onLogout,
                onOpenDeletedHistory = { q ->
                    nav.navigate("deleted_history?q=${Uri.encode(q)}")
                },
                onOpenWishlist = { nav.navigate("wishlist") }
            )
            2 -> DiscoverScreen(
                modifier = m,
                onNavigate = { route -> nav.navigate(route) }
            )
            3 -> MoreScreen(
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