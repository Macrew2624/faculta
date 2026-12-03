package com.movievault.app.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalMovies
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.movievault.app.data.secure.TokenStore
import com.movievault.app.data.preferences.PreferencesRepository
import com.movievault.app.data.local.MovieDao
import com.movievault.app.data.local.MovieDatabase
import com.movievault.app.network.NetworkModule
import com.movievault.app.network.NetworkMonitor
import com.movievault.app.network.MovieSyncScheduler
import com.movievault.app.repository.AuthRepository
import com.movievault.app.repository.ApiMovieRepository
import com.movievault.app.repository.LocationRepository
import com.movievault.app.repository.CinemaVisitRepository
import com.movievault.app.location.LocationProvider
import com.movievault.app.ui.map.CinemaMapScreen
import com.movievault.app.ui.map.CinemaMapViewModel
import com.movievault.app.ui.map.CinemaMapViewModelFactory
import com.movievault.app.ui.visits.CinemaVisitScreen
import com.movievault.app.ui.visits.CinemaVisitViewModel
import com.movievault.app.ui.visits.CinemaVisitViewModelFactory
import com.movievault.app.ui.animations.movieVaultEnterTransition
import com.movievault.app.ui.animations.movieVaultExitTransition
import com.movievault.app.sensors.SensorRepository
import com.movievault.app.sensors.OrientationRepository
import com.movievault.app.ui.auth.AuthViewModel
import com.movievault.app.ui.auth.AuthViewModelFactory
import com.movievault.app.ui.auth.AuthEvent
import com.movievault.app.ui.auth.LoginScreen
import com.movievault.app.ui.auth.RegisterScreen
import com.movievault.app.ui.home.MovieListScreen
import com.movievault.app.ui.home.MovieListViewModel
import com.movievault.app.ui.home.MovieListViewModelFactory
import com.movievault.app.ui.home.ShakeToDiscoverViewModel
import com.movievault.app.ui.home.ShakeToDiscoverViewModelFactory
import com.movievault.app.ui.details.MovieDetailsScreen
import com.movievault.app.ui.details.MovieDetailsViewModel
import com.movievault.app.ui.details.MovieDetailsViewModelFactory
import com.movievault.app.ui.form.MovieFormScreen
import com.movievault.app.ui.form.MovieFormViewModel
import com.movievault.app.ui.form.MovieFormViewModelFactory
import com.movievault.app.ui.settings.SettingsScreen
import com.movievault.app.ui.settings.SettingsViewModel
import com.movievault.app.ui.settings.SettingsViewModelFactory
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first

private data class Destination(val route: String, val label: String, val icon: ImageVector)

@Composable
fun MovieVaultApp(preferencesRepository: PreferencesRepository) {
    val navController = rememberNavController()
    val context = LocalContext.current.applicationContext
    val tokenStore: TokenStore = preferencesRepository
    val movieDatabase = remember(context) { MovieDatabase.getInstance(context) }
    val movieDao = remember(movieDatabase) { movieDatabase.movieDao() }
    val syncScheduler = remember(context) { MovieSyncScheduler(context) }
    val networkMonitor = remember(context) { NetworkMonitor(context) }
    val authRepository = remember(tokenStore) { AuthRepository(NetworkModule.authApi(tokenStore), tokenStore) }
    val authViewModel: AuthViewModel = viewModel(factory = remember(authRepository) { AuthViewModelFactory(authRepository) })

    val destinations = listOf(
        Destination("collection", "Collection", Icons.Default.Home),
        Destination("watchlist", "Watchlist", Icons.Default.BookmarkBorder),
        Destination("discover", "Discover", Icons.Default.LocalMovies),
        Destination("cinema-map", "Cinema Map", Icons.Default.Map),
        Destination("settings", "Settings", Icons.Default.Settings),
    )
    val entry by navController.currentBackStackEntryAsState()
    val currentRoute = entry?.destination?.route
    val isAuthenticationRoute = currentRoute == "login" || currentRoute == "register"
    val isMovieDetailsRoute = currentRoute == "movie/{movieId}" || currentRoute?.startsWith("movie/create") == true || currentRoute?.startsWith("movie/edit") == true

    LaunchedEffect(authViewModel) {
        authViewModel.events.collect { event ->
            if (event == AuthEvent.LogoutSucceeded) {
                navController.navigate("login") {
                    popUpTo(navController.graph.id) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }
    }
    LaunchedEffect(tokenStore) {
        // Load the persisted session once at startup; login itself owns later successful navigation.
        if (tokenStore.isLoggedIn.first()) {
            navController.navigate("collection") {
                popUpTo("login") { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    Scaffold(
        bottomBar = {
            if (!isAuthenticationRoute && !isMovieDetailsRoute) {
                NavigationBar {
                    destinations.forEach { destination ->
                        NavigationBarItem(
                            selected = currentRoute == destination.route,
                            onClick = {
                                navController.navigate(destination.route) {
                                    popUpTo(navController.graph.startDestinationId) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(destination.icon, contentDescription = destination.label) },
                            label = { Text(destination.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "login",
            modifier = Modifier.padding(padding),
            enterTransition = { movieVaultEnterTransition() },
            exitTransition = { movieVaultExitTransition() },
            popEnterTransition = { movieVaultEnterTransition() },
            popExitTransition = { movieVaultExitTransition() },
        ) {
            composable("login") {
                LoginScreen(
                    viewModel = authViewModel,
                    onLoginSucceeded = {
                        // Resume any durable Room outbox entries once the authenticated session returns.
                        syncScheduler.enqueue()
                        navController.navigate("collection") {
                            popUpTo("login") { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                    onRegisterClick = { navController.navigate("register") },
                )
            }
            composable("register") {
                RegisterScreen(
                    viewModel = authViewModel,
                    onRegistrationSucceeded = { navController.popBackStack() },
                    onLoginClick = { navController.popBackStack() },
                )
            }
            composable("collection") { backStackEntry ->
                MovieListDestination(tokenStore, movieDao, movieDatabase, networkMonitor, syncScheduler, "Your collection", backStackEntry,
                    onMovieClick = { movieId -> navController.navigate("movie/$movieId") },
                    onAddMovie = { navController.navigate("movie/create?returnRoute=collection") },
                    onEditMovie = { movieId -> navController.navigate("movie/edit/$movieId?returnRoute=collection") },
                    onLogout = authViewModel::logout,
                    onOpenCinemaMap = { navController.navigate("cinema-map") { launchSingleTop = true } })
            }
            composable("watchlist") { backStackEntry ->
                MovieListDestination(tokenStore, movieDao, movieDatabase, networkMonitor, syncScheduler, "Your watchlist", backStackEntry,
                    onMovieClick = { movieId -> navController.navigate("movie/$movieId") },
                    onAddMovie = { navController.navigate("movie/create?returnRoute=watchlist") },
                    onEditMovie = { movieId -> navController.navigate("movie/edit/$movieId?returnRoute=watchlist") },
                    onLogout = authViewModel::logout,
                    onOpenCinemaMap = { navController.navigate("cinema-map") { launchSingleTop = true } })
            }
            composable("discover") { backStackEntry ->
                MovieListDestination(tokenStore, movieDao, movieDatabase, networkMonitor, syncScheduler, "Discover", backStackEntry,
                    onMovieClick = { movieId -> navController.navigate("movie/$movieId") },
                    onAddMovie = { navController.navigate("movie/create?returnRoute=discover") },
                    onEditMovie = { movieId -> navController.navigate("movie/edit/$movieId?returnRoute=discover") },
                    onLogout = authViewModel::logout,
                    onOpenCinemaMap = { navController.navigate("cinema-map") { launchSingleTop = true } })
            }
            composable("cinema-map") { backStackEntry ->
                CinemaMapDestination(
                    preferencesRepository = preferencesRepository,
                    movieDatabase = movieDatabase,
                    backStackEntry = backStackEntry,
                    onBack = {
                        if (!navController.popBackStack()) navController.navigate("collection") { launchSingleTop = true }
                    },
                    onOpenVisits = { navController.navigate("cinema-visits") { launchSingleTop = true } },
                    onOpenMovie = { movieId -> navController.navigate("movie/$movieId") },
                )
            }
            composable("cinema-visits") { backStackEntry ->
                CinemaVisitDestination(
                    preferencesRepository = preferencesRepository,
                    movieDatabase = movieDatabase,
                    backStackEntry = backStackEntry,
                    onBack = {
                        if (!navController.popBackStack()) navController.navigate("cinema-map") { launchSingleTop = true }
                    },
                    onOpenMovie = { movieId -> navController.navigate("movie/$movieId") },
                )
            }
            composable("settings") {
                val settingsViewModel: SettingsViewModel = viewModel(
                    factory = remember(preferencesRepository, syncScheduler, movieDao) { SettingsViewModelFactory(preferencesRepository, syncScheduler, movieDao) },
                )
                SettingsScreen(viewModel = settingsViewModel, onLogout = authViewModel::logout)
            }
            composable(
                route = "movie/{movieId}",
                arguments = listOf(navArgument("movieId") { type = NavType.LongType }),
            ) { backStackEntry ->
                val movieId = backStackEntry.arguments?.getLong("movieId") ?: return@composable
                val returnRoute = navController.previousBackStackEntry?.destination?.route?.takeIf { it in setOf("collection", "watchlist", "discover", "cinema-map", "cinema-visits") } ?: "collection"
                MovieDetailsDestination(tokenStore, preferencesRepository, movieDao, movieDatabase, networkMonitor, syncScheduler, movieId, navController) { id ->
                    navController.navigate("movie/edit/$id?returnRoute=$returnRoute")
                }
            }
            composable("movie/create?returnRoute={returnRoute}", arguments = listOf(navArgument("returnRoute") { type = NavType.StringType; defaultValue = "collection" })) { entry ->
                MovieFormDestination(tokenStore, movieDao, movieDatabase, networkMonitor, syncScheduler, null, entry.arguments?.getString("returnRoute") ?: "collection", navController)
            }
            composable("movie/edit/{movieId}?returnRoute={returnRoute}", arguments = listOf(
                navArgument("movieId") { type = NavType.LongType },
                navArgument("returnRoute") { type = NavType.StringType; defaultValue = "collection" },
            )) { entry ->
                val movieId = entry.arguments?.getLong("movieId") ?: return@composable
                MovieFormDestination(tokenStore, movieDao, movieDatabase, networkMonitor, syncScheduler, movieId, entry.arguments?.getString("returnRoute") ?: "collection", navController)
            }
        }
    }
}

@Composable
private fun MovieListDestination(
    tokenStore: TokenStore,
    movieDao: MovieDao,
    movieDatabase: MovieDatabase,
    networkMonitor: NetworkMonitor,
    scheduler: MovieSyncScheduler,
    title: String,
    backStackEntry: NavBackStackEntry,
    onMovieClick: (Long) -> Unit,
    onAddMovie: () -> Unit,
    onEditMovie: (Long) -> Unit,
    onLogout: () -> Unit,
    onOpenCinemaMap: () -> Unit,
) {
    val appContext = LocalContext.current.applicationContext
    val repository = remember(tokenStore, movieDao, movieDatabase, networkMonitor, scheduler) {
        ApiMovieRepository(NetworkModule.movieApi(tokenStore), movieDao, movieDatabase, tokenStore, networkMonitor, scheduler)
    }
    val movieViewModel: MovieListViewModel = viewModel(
        factory = remember(repository) { MovieListViewModelFactory(repository) },
    )
    val shakeToDiscoverViewModel: ShakeToDiscoverViewModel? = if (title == "Your collection") {
        val sensorRepository = remember(backStackEntry, appContext) { SensorRepository(appContext) }
        val orientationRepository = remember(backStackEntry, appContext) { OrientationRepository(appContext) }
        viewModel(
            viewModelStoreOwner = backStackEntry,
            factory = remember(sensorRepository, orientationRepository, repository) {
                ShakeToDiscoverViewModelFactory(sensorRepository, orientationRepository, repository)
            },
        )
    } else null
    val refreshRequested by backStackEntry.savedStateHandle
        .getStateFlow("refreshMovies", false)
        .collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(refreshRequested) {
        if (refreshRequested) {
            movieViewModel.refresh()
            backStackEntry.savedStateHandle["refreshMovies"] = false
        }
    }
    MovieListScreen(
        viewModel = movieViewModel,
        shakeViewModel = shakeToDiscoverViewModel,
        sectionTitle = title,
        onMovieClick = onMovieClick,
        onAddMovie = onAddMovie,
        onEditMovie = onEditMovie,
        onLogout = onLogout,
        onOpenCinemaMap = onOpenCinemaMap,
    )
}

@Composable
private fun CinemaMapDestination(
    preferencesRepository: PreferencesRepository,
    movieDatabase: MovieDatabase,
    backStackEntry: NavBackStackEntry,
    onBack: () -> Unit,
    onOpenVisits: () -> Unit,
    onOpenMovie: (Long) -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val movieDao = remember(movieDatabase) { movieDatabase.movieDao() }
    val locationRepository = remember(context) { LocationRepository(LocationProvider(context)) }
    val cinemaVisitRepository = remember(movieDatabase, movieDao, preferencesRepository, locationRepository) {
        CinemaVisitRepository(movieDatabase, movieDao, movieDatabase.cinemaVisitDao(), preferencesRepository, locationRepository)
    }
    val viewModel: CinemaMapViewModel = viewModel(
        viewModelStoreOwner = backStackEntry,
        factory = remember(cinemaVisitRepository, locationRepository) {
            CinemaMapViewModelFactory(cinemaVisitRepository, locationRepository)
        },
    )
    CinemaMapScreen(viewModel = viewModel, onBack = onBack, onOpenVisits = onOpenVisits, onOpenMovie = onOpenMovie)
}

@Composable
private fun CinemaVisitDestination(
    preferencesRepository: PreferencesRepository,
    movieDatabase: MovieDatabase,
    backStackEntry: NavBackStackEntry,
    onBack: () -> Unit,
    onOpenMovie: (Long) -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val movieDao = remember(movieDatabase) { movieDatabase.movieDao() }
    val locationRepository = remember(context) { LocationRepository(LocationProvider(context)) }
    val repository = remember(movieDatabase, movieDao, preferencesRepository, locationRepository) {
        CinemaVisitRepository(movieDatabase, movieDao, movieDatabase.cinemaVisitDao(), preferencesRepository, locationRepository)
    }
    val viewModel: CinemaVisitViewModel = viewModel(
        viewModelStoreOwner = backStackEntry,
        factory = remember(repository) { CinemaVisitViewModelFactory(repository) },
    )
    CinemaVisitScreen(viewModel = viewModel, onBack = onBack, onOpenMovie = onOpenMovie)
}

@Composable
private fun MovieFormDestination(
    tokenStore: TokenStore,
    movieDao: MovieDao,
    movieDatabase: MovieDatabase,
    networkMonitor: NetworkMonitor,
    scheduler: MovieSyncScheduler,
    movieId: Long?,
    returnRoute: String,
    navController: androidx.navigation.NavHostController,
) {
    val repository = remember(tokenStore, movieDao, movieDatabase, networkMonitor, scheduler) {
        ApiMovieRepository(NetworkModule.movieApi(tokenStore), movieDao, movieDatabase, tokenStore, networkMonitor, scheduler)
    }
    val formViewModel: MovieFormViewModel = viewModel(factory = remember(movieId, repository) { MovieFormViewModelFactory(movieId, repository) })
    MovieFormScreen(
        viewModel = formViewModel,
        isEditing = movieId != null,
        onCancel = { navController.popBackStack() },
        onSaved = {
            // Keep the originating list in the back stack and ask its ViewModel to reload from the API.
            navController.getBackStackEntry(returnRoute).savedStateHandle["refreshMovies"] = true
            navController.popBackStack(returnRoute, inclusive = false)
        },
    )
}

@Composable
private fun MovieDetailsDestination(
    tokenStore: TokenStore,
    preferencesRepository: PreferencesRepository,
    movieDao: MovieDao,
    movieDatabase: MovieDatabase,
    networkMonitor: NetworkMonitor,
    scheduler: MovieSyncScheduler,
    movieId: Long,
    navController: androidx.navigation.NavHostController,
    onEditMovie: (Long) -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val repository = remember(tokenStore, movieDao, movieDatabase, networkMonitor, scheduler) {
        ApiMovieRepository(NetworkModule.movieApi(tokenStore), movieDao, movieDatabase, tokenStore, networkMonitor, scheduler)
    }
    val locationRepository = remember(context) { LocationRepository(LocationProvider(context)) }
    val cinemaVisitRepository = remember(movieDao, movieDatabase, preferencesRepository, locationRepository) {
        CinemaVisitRepository(movieDatabase, movieDao, movieDatabase.cinemaVisitDao(), preferencesRepository, locationRepository)
    }
    val viewModel: MovieDetailsViewModel = viewModel(
        factory = remember(movieId, repository, locationRepository, cinemaVisitRepository) {
            MovieDetailsViewModelFactory(movieId, repository, locationRepository, cinemaVisitRepository)
        },
    )

    fun requestListRefresh() {
        navController.previousBackStackEntry?.savedStateHandle?.set("refreshMovies", true)
    }

    MovieDetailsScreen(
        viewModel = viewModel,
        onBackToList = {
            if (viewModel.hasChanges) requestListRefresh()
            navController.popBackStack()
        },
        onMovieChanged = ::requestListRefresh,
        onMovieDeleted = {
            requestListRefresh()
            navController.popBackStack()
        },
        onEditMovie = onEditMovie,
    )
}
