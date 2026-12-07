package com.uttt.enverdelivery.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.uttt.enverdelivery.app.data.AuthGraph
import com.uttt.enverdelivery.app.ui.components.navigation.MainScaffold
import com.uttt.enverdelivery.app.ui.components.navigation.MainSection
import com.uttt.enverdelivery.app.ui.screens.auth.LoginScreen
import com.uttt.enverdelivery.app.ui.screens.auth.RegisterScreen
import com.uttt.enverdelivery.app.ui.screens.detail.ArticleDetailScreen
import com.uttt.enverdelivery.app.ui.screens.onboarding.WelcomeSuccessScreen
import com.uttt.enverdelivery.app.ui.screens.welcome.WelcomeScreen
import java.util.UUID

@Composable
fun AppNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    avisoPedido: AvisoPedidoEvento? = null,
    esAvisoVigente: (UUID) -> Boolean = { false },
    onAvisoConfirmado: (UUID) -> Unit = {},
    haySesionInicial: Boolean = false
) {
    val context = LocalContext.current
    val navigationActions = remember(navController) { NavigationActions(navController) }
    // FT-04: "Pedir" en el detalle marca esta bandera y regresa a Home; MainScaffold
    // selecciona la sección Pedidos (y la consume) vía seccionSolicitada.
    var seccionPedidosPendiente by remember { mutableStateOf(false) }
    val avisoActual by rememberUpdatedState(avisoPedido)
    val vigente by rememberUpdatedState(esAvisoVigente)
    val confirmar by rememberUpdatedState(onAvisoConfirmado)
    val entrada by navController.currentBackStackEntryAsState()
    LaunchedEffect(avisoPedido?.id, entrada) {
        val evento = avisoActual ?: return@LaunchedEffect
        if (vigente(evento.id) && entrada?.destination?.route == NavRoutes.ARTICLE_DETAIL) {
            navigationActions.returnFromDetail()
        }
    }

    NavHost(
        navController = navController,
        // Con sesión: Home como raíz (el tap de notificación no re-pide login).
        startDestination = if (haySesionInicial) NavRoutes.HOME else NavRoutes.WELCOME,
        modifier = modifier
    ) {
        composable(NavRoutes.WELCOME) {
            WelcomeScreen(
                onNavigateToLogin = navigationActions::navigateToLogin
            )
        }
        composable(NavRoutes.LOGIN) {
            LoginScreen(
                onLoginClick = { _, _ ->
                    navigationActions.navigateToHome()
                },
                onRegisterClick = navigationActions::navigateToRegister,
                onForgotPasswordClick = {
                    // Preparado para la futura pantalla de recuperación de contraseña
                }
            )
        }
        composable(NavRoutes.REGISTER) {
            RegisterScreen(
                onBackClick = navigationActions::returnToLogin,
                onSubmitClick = navigationActions::navigateToRegisterSuccess,
                onLoginRedirectClick = navigationActions::returnToLogin
            )
        }
        composable(NavRoutes.REGISTER_SUCCESS) {
            WelcomeSuccessScreen(
                // Registro completado: SÓLO puede pasar por el login (no hay
                // sesión todavía; ir a Home sería un bypass de autenticación).
                onIniciarSesionClick = navigationActions::navigateToLogin
            )
        }
        composable(NavRoutes.HOME) {
            val aviso = avisoActual?.takeIf { vigente(it.id) }
            // Home y sus secciones comparten la barra inferior fija de MainScaffold
            MainScaffold(
                onArticleClick = navigationActions::navigateToArticleDetail,
                seccionSolicitada = MainSection.PEDIDOS.takeIf { seccionPedidosPendiente },
                onSeccionConsumida = { seccionPedidosPendiente = false },
                avisoPedido = aviso,
                esAvisoVigente = { vigente(it) },
                onAvisoConfirmado = { confirmar(it) },
                onCerrarSesion = navigationActions::cerrarSesionIrALogin,
                onSesionAltaRechazada = {
                    if (!AuthGraph.sesion(context).haySesion()) navigationActions.cerrarSesionIrALogin()
                }
            )
        }
        composable(NavRoutes.ARTICLE_DETAIL) { backStackEntry ->
            // Detalle FT-02: push full-screen; volver = popBackStack (regresa a Home).
            // FT-04: "Pedir" registra el pedido local y regresa con la bandera de sección
            ArticleDetailScreen(
                articleId = backStackEntry.arguments?.getString("articleId").orEmpty(),
                onBackClick = navigationActions::returnFromDetail,
                onPedirClick = {
                    seccionPedidosPendiente = true
                    navigationActions.returnFromDetail()
                }
            )
        }
    }
}
