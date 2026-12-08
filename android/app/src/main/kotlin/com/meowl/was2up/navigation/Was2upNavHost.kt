package com.meowl.was2up.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.meowl.was2up.R
import com.meowl.was2up.appointment.ui.AppointmentDetailActions
import com.meowl.was2up.appointment.ui.AppointmentDetailScreen
import com.meowl.was2up.appointment.ui.HomeScreen
import com.meowl.was2up.common.ui.InProgressScreen

/**
 * 앱 전체 내비게이션. 각 화면 PR에서 InProgressScreen을 실제 화면으로 바꾼다.
 * 시작 화면은 로그인 상태에 따라 정해야 하므로(FR-U-01) 토큰 저장이 생기면(E3) 바깥에서 [startDestination]을 넘긴다.
 */
@Composable
fun Was2upNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    startDestination: Any = HomeRoute,
) {
    val onBack: () -> Unit = { navController.popBackStack() }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
    ) {
        composable<LoginRoute> {
            InProgressScreen(titleRes = R.string.login_title)
        }
        composable<HomeRoute> {
            HomeScreen(
                onAppointmentClick = { navController.navigate(AppointmentDetailRoute(it)) },
                onCreateClick = { navController.navigate(AppointmentEditRoute()) },
                onSettingsClick = { navController.navigate(SettingsRoute) },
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
                ),
            )
        }
        composable<AppointmentEditRoute> { entry ->
            val route = entry.toRoute<AppointmentEditRoute>()
            val titleRes = if (route.appointmentId == null) {
                R.string.appointment_create_title
            } else {
                R.string.appointment_edit_title
            }
            InProgressScreen(titleRes = titleRes, onBack = onBack)
        }
        composable<InviteRoute> {
            InProgressScreen(titleRes = R.string.invite_title, onBack = onBack)
        }
        composable<DepartureRoute> {
            InProgressScreen(titleRes = R.string.departure_title, onBack = onBack)
        }
        composable<RecommendationRoute> {
            InProgressScreen(titleRes = R.string.recommendation_title, onBack = onBack)
        }
        composable<SettingsRoute> {
            InProgressScreen(titleRes = R.string.settings_title, onBack = onBack)
        }
    }
}
