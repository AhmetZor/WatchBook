package com.example.watchbook

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.setupActionBarWithNavController
import com.google.android.material.appbar.MaterialToolbar
import com.example.watchbook.R
import com.example.watchbook.databinding.ActivityMainBinding
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import timber.log.Timber

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        Timber.plant(Timber.DebugTree()) // logging

        // Enable edge-to-edge and apply safe padding for status bar / cutouts
        WindowCompat.setDecorFitsSystemWindows(window, false)
        ViewCompat.setOnApplyWindowInsetsListener(binding.appBarLayout) { view, insets ->
            val statusBarInsets = insets.getInsets(WindowInsetsCompat.Type.statusBars())
            val minTopPaddingPx = dpToPx(30)
            val resolvedTopPadding = if (statusBarInsets.top < minTopPaddingPx) minTopPaddingPx else statusBarInsets.top
            view.updatePadding(top = resolvedTopPadding)
            insets
        }

        // Setup toolbar as ActionBar
        val toolbar: MaterialToolbar = findViewById(R.id.toolbar)
        setSupportActionBar(toolbar)
        // Center titles across the app
        toolbar.isTitleCentered = true

        val navHost = supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment
		val navController = navHost.navController
        val appBarConfiguration = AppBarConfiguration(setOf(
            R.id.homeFragment
        ))
        setupActionBarWithNavController(navController, appBarConfiguration)

        // Set a stable default toolbar appearance using theme surface
        toolbar.setBackgroundColor(com.google.android.material.color.MaterialColors.getColor(toolbar, com.google.android.material.R.attr.colorSurface))
        toolbar.title = "Explore"
        toolbar.navigationIcon = androidx.appcompat.content.res.AppCompatResources.getDrawable(this, R.drawable.ic_menu)
		toolbar.setNavigationOnClickListener {
			// HomeFragment will handle toggling the menu when visible; keep default no-op otherwise
		}

		// Eliminate title/icon flicker by setting them immediately on destination changes
		navController.addOnDestinationChangedListener { _, destination, _ ->
			when (destination.id) {
				R.id.homeFragment -> {
					supportActionBar?.setDisplayHomeAsUpEnabled(false)
					toolbar.title = "Explore"
					toolbar.navigationIcon = androidx.appcompat.content.res.AppCompatResources.getDrawable(this, R.drawable.ic_menu)
				}
				R.id.searchFragment -> {
					supportActionBar?.setDisplayHomeAsUpEnabled(true)
					toolbar.title = "Search"
					toolbar.navigationIcon = androidx.appcompat.content.res.AppCompatResources.getDrawable(this, R.drawable.ic_arrow_left)
				}
				R.id.settingsFragment -> {
					supportActionBar?.setDisplayHomeAsUpEnabled(true)
					toolbar.title = "Settings"
					toolbar.navigationIcon = androidx.appcompat.content.res.AppCompatResources.getDrawable(this, R.drawable.ic_arrow_left)
				}
				R.id.detailFragment -> {
					supportActionBar?.setDisplayHomeAsUpEnabled(true)
					// Title is set by DetailFragment once data loads; keep it blank initially
					toolbar.title = ""
					toolbar.navigationIcon = androidx.appcompat.content.res.AppCompatResources.getDrawable(this, R.drawable.ic_arrow_left)
				}
				R.id.stampbookFragment -> {
					supportActionBar?.setDisplayHomeAsUpEnabled(true)
					toolbar.title = "WatchBook"
					toolbar.navigationIcon = androidx.appcompat.content.res.AppCompatResources.getDrawable(this, R.drawable.ic_arrow_left)
				}
			}
		}
    }

    fun getToolbar(): MaterialToolbar = findViewById(R.id.toolbar)

    override fun onSupportNavigateUp(): Boolean {
        val navHost = supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment
        return navHost.navController.navigateUp() || super.onSupportNavigateUp()
    }

    private fun dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density).toInt()
}
