package com.meowl.was2up.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.meowl.was2up.appointment.ui.AppointmentDetailActions
import com.meowl.was2up.appointment.ui.AppointmentDetailScreen
import com.meowl.was2up.appointment.ui.AppointmentEditScreen
import com.meowl.was2up.appointment.ui.DepartureScreen
import com.meowl.was2up.appointment.ui.HomeScreen
import com.meowl.was2up.appointment.ui.InviteScreen
import com.meowl.was2up.appointment.ui.JoinScreen
import com.meowl.was2up.main.MainScreen
import com.meowl.was2up.auth.ui.LoginDestination
import com.meowl.was2up.auth.ui.LoginScreen
import com.meowl.was2up.auth.ui.ProfileSetupScreen
import com.meowl.was2up.recommendation.ui.RecommendationScreen
import com.meowl.was2up.settings.ui.SettingsScreen

/**
 * 앱 전체 내비게이션(SCR-01~08).
 * 시작 화면은 MainActivity가 로그인 상태(SessionState)를 보고 [startDestination]으로 넘긴다(FR-U-01).
 */
@Composable
fun Was2upNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    startDestination: Any = LoginRoute,
    /** 초대 링크로 들어온 코드. 로그인된 상태가 되면 참여 화면을 열고 [onJoinCodeConsumed]로 알린다. */
    pendingJoinCode: String? = null,
    onJoinCodeConsumed: () -> Unit = {},
) {
    val onBack: () -> Unit = { navController.popBackStack() }

    // 초대 링크는 로그인된 상태(시작 화면이 메인)에서만 처리한다. 로그인 전이면 로그인한 뒤 이어서 처리된다.
    if (pendingJoinCode != null && startDestination == MainRoute) {
        LaunchedEffect(pendingJoinCode) {
            navController.navigate(JoinRoute(pendingJoinCode))
            onJoinCodeConsumed()
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
    ) {
        composable<LoginRoute> {
            LoginScreen(
                onNavigate = { destination ->
                    val next: Any = when (destination) {
                        LoginDestination.PROFILE_SETUP -> ProfileSetupRoute
                        LoginDestination.HOME -> MainRoute
                    }
                    navController.navigate(next) { popUpTo<LoginRoute> { inclusive = true } }
                },
            )
        }
        composable<ProfileSetupRoute> {
            ProfileSetupScreen(
                onSaved = { navController.navigate(MainRoute) { popUpTo<ProfileSetupRoute> { inclusive = true } } },
            )
        }
        composable<MainRoute> {
            MainScreen(
                onAppointmentClick = { navController.navigate(AppointmentDetailRoute(it)) },
                onCreateClick = { navController.navigate(AppointmentEditRoute()) },
                onSeeAllClick = { navController.navigate(HomeRoute) },
                onSettingsClick = { navController.navigate(SettingsRoute) },
            )
        }
        composable<JoinRoute> {
            JoinScreen(
                onJoined = { id -> navController.navigate(AppointmentDetailRoute(id)) { popUpTo<JoinRoute> { inclusive = true } } },
                onClose = { navController.navigate(HomeRoute) { popUpTo<JoinRoute> { inclusive = true } } },
            )
        }
        composable<HomeRoute> {
            HomeScreen(
                onAppointmentClick = { navController.navigate(AppointmentDetailRoute(it)) },
                onCreateClick = { navController.navigate(AppointmentEditRoute()) },
                onSettingsClick = { navController.navigate(SettingsRoute) },
                onHomeClick = { navController.navigate(MainRoute) { popUpTo<MainRoute> { inclusive = false } } },
            )
        }
        composable<AppointmentDetailRoute> {
            AppointmentDetailScreen(
                actions = AppointmentDetailActions(
                    onBack = onBack,
                    onDepartureClick = { navController.navigate(DepartureRoute(it)) },
                    onRecommendationClick = { navController.navigate(RecommendationRoute(it)) },
                    onInviteClick = { navController.navigate(InviteRoute(it)) },
                    onEditClick = { navController.navigate(AppointmentEditRoute(it)) },
                    onClosed = onBack,
                ),
            )
        }
        composable<AppointmentEditRoute> {
            AppointmentEditScreen(
                onBack = onBack,
                onCreated = { id ->
                    navController.navigate(AppointmentDetailRoute(id)) { popUpTo<AppointmentEditRoute> { inclusive = true } }
                },
            )
        }
        composable<InviteRoute> {
            InviteScreen(onBack = onBack)
        }
        composable<DepartureRoute> {
            DepartureScreen(onBack = onBack)
        }
        composable<RecommendationRoute> {
            RecommendationScreen(onBack = onBack)
        }
        composable<SettingsRoute> {
            SettingsScreen(onBack = onBack)
        }
    }
}
