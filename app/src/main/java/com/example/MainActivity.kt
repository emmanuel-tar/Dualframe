package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.domain.model.EditSessionInput
import com.example.ui.camera.CameraScreen
import com.example.ui.camera.CameraViewModel
import com.example.ui.edit.EditScreen
import com.example.ui.edit.EditViewModel
import com.example.ui.edit.PendingEditStore
import com.example.ui.gallery.GalleryScreen
import com.example.ui.gallery.GalleryViewModel
import com.example.ui.review.PendingReviewStore
import com.example.ui.review.ReviewScreen
import com.example.ui.review.ReviewViewModel
import com.example.ui.settings.SettingsScreen
import com.example.ui.settings.SettingsViewModel
import com.example.ui.theme.DualFrameTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.serialization.Serializable
import javax.inject.Inject

@Serializable
object CameraRoute

@Serializable
object ReviewRoute

@Serializable
object GalleryRoute

@Serializable
object SettingsRoute

@Serializable
object EditRoute

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var pendingReviewStore: PendingReviewStore

    @Inject
    lateinit var pendingEditStore: PendingEditStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            DualFrameTheme {
                DualFrameNavHost(
                    pendingReviewStore = pendingReviewStore,
                    pendingEditStore = pendingEditStore
                )
            }
        }
    }
}

@Composable
private fun DualFrameNavHost(
    pendingReviewStore: PendingReviewStore,
    pendingEditStore: PendingEditStore
) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = CameraRoute
    ) {
        composable<CameraRoute> {
            val cameraViewModel: CameraViewModel = hiltViewModel()
            CameraScreen(
                viewModel = cameraViewModel,
                onOpenReview = { result ->
                    pendingReviewStore.setCapture(result)
                    navController.navigate(ReviewRoute)
                },
                onOpenGallery = {
                    navController.navigate(GalleryRoute)
                },
                onOpenSettings = {
                    navController.navigate(SettingsRoute)
                }
            )
        }

        composable<ReviewRoute> {
            val reviewViewModel: ReviewViewModel = hiltViewModel()
            ReviewScreen(
                viewModel = reviewViewModel,
                onDoneRetake = {
                    navController.popBackStack()
                },
                onSavedNavigateBack = {
                    navController.popBackStack()
                },
                onOpenEditor = { capture ->
                    pendingEditStore.setSession(
                        EditSessionInput(
                            baseName = capture.baseName,
                            isVideo = capture.isVideo,
                            landscapeUri = capture.landscapeUri,
                            portraitUri = capture.portraitUri
                        )
                    )
                    navController.navigate(EditRoute)
                }
            )
        }

        composable<GalleryRoute> {
            val galleryViewModel: GalleryViewModel = hiltViewModel()
            GalleryScreen(
                viewModel = galleryViewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onOpenEditor = { session ->
                    pendingEditStore.setSession(session)
                    navController.navigate(EditRoute)
                }
            )
        }

        composable<EditRoute> {
            val editViewModel: EditViewModel = hiltViewModel()
            EditScreen(
                viewModel = editViewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onExportCompleted = { exportedResult ->
                    pendingReviewStore.setCapture(exportedResult)
                    navController.navigate(ReviewRoute) {
                        popUpTo(EditRoute) { inclusive = true }
                    }
                }
            )
        }

        composable<SettingsRoute> {
            val settingsViewModel: SettingsViewModel = hiltViewModel()
            SettingsScreen(
                viewModel = settingsViewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }
    }
}
