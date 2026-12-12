package com.hisokadrip.spacegoat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hisokadrip.spacegoat.ui.BiggestScreen
import com.hisokadrip.spacegoat.ui.C
import com.hisokadrip.spacegoat.ui.CleanScreen
import com.hisokadrip.spacegoat.ui.DeleteDialog
import com.hisokadrip.spacegoat.ui.DupesScreen
import com.hisokadrip.spacegoat.ui.ExploreScreen
import com.hisokadrip.spacegoat.ui.HomeScreen
import com.hisokadrip.spacegoat.ui.SpaceGoatTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { SpaceGoatTheme { App() } }
    }

}

@Composable
fun App(vm: AppViewModel = viewModel()) {
    // Coming back from the "All files access" screen: check again.
    LifecycleResumeEffect(Unit) {
        vm.checkAccess()
        onPauseOrDispose { }
    }
    Scaffold(
        containerColor = C.bg,
        bottomBar = {
            NavigationBar(containerColor = C.panel) {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = vm.tab == t,
                        onClick = { vm.tab = t; vm.showApps = false },
                        icon = { Icon(iconFor(t), null) },
                        label = { Text(t.label, fontSize = 11.sp, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = C.text,
                            selectedTextColor = C.text,
                            indicatorColor = C.accent.copy(alpha = 0.35f),
                            unselectedIconColor = C.muted,
                            unselectedTextColor = C.muted,
                        ),
                    )
                }
            }
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().background(C.bg).padding(pad)) {
            if (vm.showApps) com.hisokadrip.spacegoat.ui.AppsScreen(vm) else when (vm.tab) {
                Tab.Home -> HomeScreen(vm)
                Tab.Explore -> ExploreScreen(vm)
                Tab.Clean -> CleanScreen(vm)
                Tab.Dupes -> DupesScreen(vm)
                Tab.Biggest -> BiggestScreen(vm)
            }
        }
    }
    vm.deleting?.let { DeleteDialog(it, onStop = { vm.stopDelete() }, onClose = { vm.closeDelete() }) }
    com.hisokadrip.spacegoat.clean.AppCleaner.status?.takeIf { it.finished }?.let { st ->
        androidx.compose.runtime.LaunchedEffect(st) { vm.checkAccess(); vm.loadApps() }
        com.hisokadrip.spacegoat.ui.CleanResultDialog(vm, st)
    }
}

private fun iconFor(t: Tab) = when (t) {
    Tab.Home -> Icons.Outlined.Home
    Tab.Explore -> Icons.Outlined.DonutLarge
    Tab.Clean -> Icons.Outlined.CleaningServices
    Tab.Dupes -> Icons.Outlined.ContentCopy
    Tab.Biggest -> Icons.Outlined.Leaderboard
}
