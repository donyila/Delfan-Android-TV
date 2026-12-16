package com.delfan.tv.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.delfan.tv.DelfanTvApplication
import com.delfan.tv.R
import com.delfan.tv.domain.repository.DataMode
import com.delfan.tv.navigation.Routes
import com.delfan.tv.ui.components.TvFocusable
import com.delfan.tv.ui.screens.AccountScreen
import com.delfan.tv.ui.screens.CatalogKind
import com.delfan.tv.ui.screens.CatalogScreen
import com.delfan.tv.ui.screens.CollectionDetailScreen
import com.delfan.tv.ui.screens.CollectionsScreen
import com.delfan.tv.ui.screens.DetailsScreen
import com.delfan.tv.ui.screens.GenresScreen
import com.delfan.tv.ui.screens.HomeScreen
import com.delfan.tv.ui.screens.LoginScreen
import com.delfan.tv.ui.screens.PlayerScreen
import com.delfan.tv.ui.screens.SearchScreen
import com.delfan.tv.ui.screens.SettingsScreen
import com.delfan.tv.ui.screens.SupportScreen
import com.delfan.tv.ui.theme.DelfanPalette

private data class RailEntry(val route: String, val label: String, val icon: ImageVector)

private val railEntries = listOf(
    RailEntry(Routes.HOME, "خانه", Icons.Filled.Home),
    RailEntry(Routes.MOVIES, "فیلم‌ها", Icons.Filled.PlayArrow),
    RailEntry(Routes.SERIES, "سریال‌ها", Icons.AutoMirrored.Filled.List),
    RailEntry(Routes.GENRES, "ژانرها", Icons.Filled.Star),
    RailEntry(Routes.COLLECTIONS, "مجموعه‌ها", Icons.Filled.Favorite),
    RailEntry(Routes.SEARCH, "جستجو", Icons.Filled.Search),
    RailEntry(Routes.ACCOUNT, "حساب کاربری", Icons.Filled.Person),
    RailEntry(Routes.SETTINGS, "تنظیمات", Icons.Filled.Settings),
    RailEntry(Routes.SUPPORT, "پشتیبانی", Icons.Filled.Info),
)

@Composable
fun DelfanApp() {
    val context = LocalContext.current
    val container = remember { (context.applicationContext as DelfanTvApplication).container }
    val mode by container.settings.dataMode.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showRail = currentRoute == null || currentRoute in Routes.topLevel

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(DelfanPalette.Background),
    ) {
        if (showRail) {
            DelfanRail(
                currentRoute = currentRoute,
                mode = mode,
                onNavigate = { route -> navController.navigateTopLevel(route) },
            )
        }
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        ) {
            composable(Routes.HOME) {
                HomeScreen(
                    container = container,
                    onOpenItem = { navController.navigate(Routes.details(it.id)) },
                    onOpenSearch = { navController.navigateTopLevel(Routes.SEARCH) },
                    onOpenCollection = { navController.navigate(Routes.collection(it.id)) },
                    onOpenMovies = { navController.navigateTopLevel(Routes.MOVIES) },
                    onOpenSeries = { navController.navigateTopLevel(Routes.SERIES) },
                    onPlay = { mediaId, episodeId -> navController.navigate(Routes.player(mediaId, episodeId)) },
                )
            }
            composable(Routes.MOVIES) {
                CatalogScreen(
                    container = container,
                    title = "فیلم‌های سینمایی",
                    kind = CatalogKind.MOVIES,
                    onOpenItem = { navController.navigate(Routes.details(it.id)) },
                )
            }
            composable(Routes.SERIES) {
                CatalogScreen(
                    container = container,
                    title = "سریال‌ها",
                    kind = CatalogKind.SERIES,
                    onOpenItem = { navController.navigate(Routes.details(it.id)) },
                )
            }
            composable(Routes.GENRES) {
                GenresScreen(
                    container = container,
                    onOpenGenre = { navController.navigate(Routes.genre(it.id)) },
                )
            }
            composable(
                route = Routes.GENRE_PATTERN,
                arguments = listOf(navArgument("id") { type = NavType.StringType }),
            ) { entry ->
                val genreId = entry.arguments?.getString("id").orEmpty()
                CatalogScreen(
                    container = container,
                    title = "ژانر",
                    kind = CatalogKind.GENRE,
                    genreId = genreId,
                    onOpenItem = { navController.navigate(Routes.details(it.id)) },
                )
            }
            composable(Routes.COLLECTIONS) {
                CollectionsScreen(
                    container = container,
                    onOpenCollection = { navController.navigate(Routes.collection(it.id)) },
                )
            }
            composable(
                route = Routes.COLLECTION_PATTERN,
                arguments = listOf(navArgument("id") { type = NavType.StringType }),
            ) { entry ->
                val collectionId = entry.arguments?.getString("id").orEmpty()
                CollectionDetailScreen(
                    container = container,
                    collectionId = collectionId,
                    onOpenItem = { navController.navigate(Routes.details(it.id)) },
                )
            }
            composable(Routes.SEARCH) {
                SearchScreen(
                    container = container,
                    onOpenItem = { navController.navigate(Routes.details(it.id)) },
                )
            }
            composable(
                route = Routes.DETAILS_PATTERN,
                arguments = listOf(navArgument("id") { type = NavType.StringType }),
            ) { entry ->
                val id = entry.arguments?.getString("id").orEmpty()
                DetailsScreen(
                    mediaId = id,
                    container = container,
                    onBack = { navController.popBackStack() },
                    onPlay = { mediaId, episodeId -> navController.navigate(Routes.player(mediaId, episodeId)) },
                    onOpenItem = { navController.navigate(Routes.details(it.id)) },
                )
            }
            composable(
                route = Routes.PLAYER_PATTERN,
                arguments = listOf(
                    navArgument("id") { type = NavType.StringType },
                    navArgument("episodeId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                ),
            ) { entry ->
                val id = entry.arguments?.getString("id").orEmpty()
                val episodeId = entry.arguments?.getString("episodeId")
                PlayerScreen(
                    mediaId = id,
                    episodeId = episodeId,
                    container = container,
                    onBack = { navController.popBackStack() },
                )
            }
            composable(Routes.ACCOUNT) {
                AccountScreen(
                    container = container,
                    onLogin = { navController.navigate(Routes.LOGIN) },
                    onPlay = { mediaId, episodeId -> navController.navigate(Routes.player(mediaId, episodeId)) },
                    onOpenItem = { navController.navigate(Routes.details(it.id)) },
                )
            }
            composable(Routes.LOGIN) {
                LoginScreen(
                    auth = container.auth,
                    settings = container.settings,
                    onBack = { navController.popBackStack() },
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(settings = container.settings, container = container)
            }
            composable(Routes.SUPPORT) {
                SupportScreen(container = container)
            }
        }
    }
}

private fun NavHostController.navigateTopLevel(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun DelfanRail(
    currentRoute: String?,
    mode: DataMode,
    onNavigate: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .width(180.dp)
            .fillMaxHeight()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0C2038), Color(0xFF080D17), Color(0xFF070B12))
                )
            )
            .padding(vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 14.dp),
        ) {
            Image(
                painter = painterResource(R.drawable.ic_delfan_logo),
                contentDescription = null,
                colorFilter = ColorFilter.tint(Color.White),
                modifier = Modifier.size(34.dp),
            )
            Text(
                text = "دلفان",
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
            )
        }
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            railEntries.forEach { entry ->
                RailItem(
                    entry = entry,
                    selected = currentRoute == entry.route,
                    onClick = { onNavigate(entry.route) },
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = if (mode == DataMode.REMOTE) "حالت: سرور دلفان" else "حالت: نمونه آفلاین",
                style = MaterialTheme.typography.labelMedium,
                color = if (mode == DataMode.REMOTE) DelfanPalette.Good else DelfanPalette.Warning,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun RailItem(
    entry: RailEntry,
    selected: Boolean,
    onClick: () -> Unit,
) {
    TvFocusable(
        onClick = onClick,
        modifier = Modifier
            .width(156.dp)
            .height(42.dp),
        shape = RoundedCornerShape(10.dp),
        focusedScale = 1.04f,
        background = if (selected) Color(0xFF12345A) else Color.Transparent,
        focusedBackground = DelfanPalette.Blue,
        unfocusedBorder = if (selected) DelfanPalette.BlueBright.copy(alpha = 0.5f) else Color.Transparent,
        focusedBorder = DelfanPalette.Accent,
        borderWidth = 1,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = entry.icon,
                contentDescription = null,
                tint = if (selected) DelfanPalette.Accent else DelfanPalette.TextSecondary,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = entry.label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) DelfanPalette.TextPrimary else DelfanPalette.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
