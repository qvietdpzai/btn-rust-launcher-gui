package dev.btn.rustlauncher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.btn.rustlauncher.theme.BtnTheme
import dev.btn.rustlauncher.ui.AboutScreen
import dev.btn.rustlauncher.ui.ReleasesScreen
import dev.btn.rustlauncher.ui.ServersScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            BtnTheme {
                App()
            }
        }
    }
}

@Composable
fun App() {
    var tab by rememberSaveable { mutableIntStateOf(0) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    icon = { Icon(Icons.Outlined.Dns, contentDescription = stringResource(R.string.nav_servers)) },
                    label = { Text(stringResource(R.string.nav_servers)) }
                )
                NavigationBarItem(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    icon = { Icon(Icons.Outlined.Download, contentDescription = stringResource(R.string.nav_releases)) },
                    label = { Text(stringResource(R.string.nav_releases)) }
                )
                NavigationBarItem(
                    selected = tab == 2,
                    onClick = { tab = 2 },
                    icon = { Icon(Icons.Outlined.Info, contentDescription = stringResource(R.string.nav_about)) },
                    label = { Text(stringResource(R.string.nav_about)) }
                )
            }
        }
    ) { innerPadding ->
        val screenModifier = Modifier.fillMaxSize().padding(innerPadding)
        when (tab) {
            0 -> ServersScreen(modifier = screenModifier)
            1 -> ReleasesScreen(modifier = screenModifier)
            2 -> AboutScreen(modifier = screenModifier)
            else -> ServersScreen(modifier = screenModifier)
        }
    }
}
