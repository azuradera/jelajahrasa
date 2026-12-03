package com.bayu.jelajahrasa

import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.navOptions
import com.bayu.jelajahrasa.databinding.ActivityMainBinding
import com.bayu.jelajahrasa.ui.collection.SharedCollectionEventViewModel
import com.bayu.jelajahrasa.util.showAppSnackbar
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var navController: NavController

    private val sharedCollectionEventViewModel: SharedCollectionEventViewModel by viewModels()

    private val mainDestinations = setOf(
        R.id.homeFragment,
        R.id.exploreFragment,
        R.id.collectionFragment,
        R.id.profileFragment
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemePreferences.applyTheme(
            ThemePreferences.getTheme(this)
        )

        super.onCreate(savedInstanceState)

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment) as NavHostFragment

        navController = navHostFragment.navController

        setupCustomBottomNav()
        setupGlobalSnackbar()

        navController.addOnDestinationChangedListener { _, destination, _ ->
            val show = destination.id in mainDestinations
            binding.bottomNavCard.visibility = if (show) View.VISIBLE else View.GONE
            updateBottomNavSelection(destination.id)
        }

        if (
            savedInstanceState == null &&
            FirebaseAuth.getInstance().currentUser != null
        ) {
            navController.navigate(
                R.id.homeFragment,
                null,
                navOptions {
                    popUpTo(R.id.loginFragment) {
                        inclusive = true
                    }
                }
            )
        }
    }

    private fun setupGlobalSnackbar() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                sharedCollectionEventViewModel.snackEvents.collect { message ->
                    binding.root.showAppSnackbar(message)
                }
            }
        }
    }

    private fun setupCustomBottomNav() {
        binding.navHome.setOnClickListener {
            navigateToDestination(R.id.homeFragment)
        }
        binding.navExplore.setOnClickListener {
            navigateToDestination(R.id.exploreFragment)
        }
        binding.navCollection.setOnClickListener {
            navigateToDestination(R.id.collectionFragment)
        }
        binding.navProfile.setOnClickListener {
            navigateToDestination(R.id.profileFragment)
        }
    }

    private fun navigateToDestination(destinationId: Int) {
        if (navController.currentDestination?.id == destinationId) return

        val options = navOptions {
            popUpTo(navController.graph.startDestinationId) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }

        navController.navigate(destinationId, null, options)
    }

    private fun updateBottomNavSelection(currentId: Int) {
        val activeAccentColor = ContextCompat.getColor(this, R.color.theme_secondary)
        val onActiveAccentColor = ContextCompat.getColor(this, R.color.theme_on_secondary)
        val inactiveColor = ContextCompat.getColor(this, R.color.theme_text_secondary)

        val activeIndex = when (currentId) {
            R.id.homeFragment -> 0
            R.id.exploreFragment -> 1
            R.id.collectionFragment -> 2
            R.id.profileFragment -> 3
            else -> 0
        }

        val items = listOf(
            Triple(binding.navHomeIndicator, binding.navHomeIcon, binding.navHomeText),
            Triple(binding.navExploreIndicator, binding.navExploreIcon, binding.navExploreText),
            Triple(binding.navCollectionIndicator, binding.navCollectionIcon, binding.navCollectionText),
            Triple(binding.navProfileIndicator, binding.navProfileIcon, binding.navProfileText)
        )

        for ((index, item) in items.withIndex()) {
            val (indicator, icon, text) = item
            if (index == activeIndex) {
                indicator.backgroundTintList = android.content.res.ColorStateList.valueOf(activeAccentColor)
                icon.setColorFilter(onActiveAccentColor)
                text.setTextColor(activeAccentColor)
                text.setTypeface(null, android.graphics.Typeface.BOLD)
            } else {
                indicator.backgroundTintList = android.content.res.ColorStateList.valueOf(android.graphics.Color.TRANSPARENT)
                icon.setColorFilter(inactiveColor)
                text.setTextColor(inactiveColor)
                text.setTypeface(null, android.graphics.Typeface.NORMAL)
            }
        }
    }

    fun setBottomNavVisibility(visible: Boolean) {
        val navHostFragment = supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as? NavHostFragment
        val currentFragment = navHostFragment?.childFragmentManager?.fragments?.firstOrNull()

        val isMultiSelection = when (currentFragment) {
            is com.bayu.jelajahrasa.ui.explore.ExploreFragment -> currentFragment.isMultiSelectionActive()
            is com.bayu.jelajahrasa.ui.collection.CollectionFragment -> currentFragment.isMultiSelectionActive()
            else -> false
        }

        val show = visible && !isMultiSelection && (::navController.isInitialized && navController.currentDestination?.id in mainDestinations)
        binding.bottomNavCard.visibility = if (show) View.VISIBLE else View.GONE
    }
}
