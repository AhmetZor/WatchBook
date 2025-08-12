package com.example.watchbook

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.setupActionBarWithNavController
import com.google.android.material.appbar.MaterialToolbar
import com.example.watchbook.R
import com.example.watchbook.databinding.ActivityMainBinding
import com.example.watchbook.domain.repository.MovieRepository
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import timber.log.Timber

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    
    @Inject
    lateinit var repo: MovieRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        Timber.plant(Timber.DebugTree()) // logging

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

        // Set a stable default toolbar appearance to prevent flicker
        toolbar.setBackgroundColor(android.graphics.Color.BLACK)
        toolbar.title = "Explore"
        toolbar.navigationIcon = androidx.appcompat.content.res.AppCompatResources.getDrawable(this, R.drawable.ic_menu)
        toolbar.setNavigationOnClickListener {
            // HomeFragment will handle toggling the menu when visible; keep default no-op otherwise
        }
    }

    fun getToolbar(): MaterialToolbar = findViewById(R.id.toolbar)

    override fun onSupportNavigateUp(): Boolean {
        val navHost = supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment
        return navHost.navController.navigateUp() || super.onSupportNavigateUp()
    }
}
