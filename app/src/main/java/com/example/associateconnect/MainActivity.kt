package com.example.associateconnect

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import com.example.associateconnect.Fragments.*
import com.example.associateconnect.databinding.ActivityMainBinding
import com.qamar.curvedbottomnaviagtion.CurvedBottomNavigation

class MainActivity : AppCompatActivity() {
    private val binding by lazy {
        ActivityMainBinding.inflate(layoutInflater)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        setupCurvedBottomNavigation()
    }

    private fun setupCurvedBottomNavigation() {
        val bottomNavigation = findViewById<CurvedBottomNavigation>(R.id.bottomNavigation)

        // Add menu items
        bottomNavigation.add(
            CurvedBottomNavigation.Model(
                id = 1,
                title = "",
                icon = R.drawable.home
            )
        )



        bottomNavigation.add(
            CurvedBottomNavigation.Model(
                id = 2,
                title = "",
                icon = R.drawable.user
            )
        )

        // Set click listener
        bottomNavigation.setOnClickMenuListener { model ->
            when (model.id) {
                1 -> replaceFragment(HomeFragment())
                2 -> replaceFragment(ProfileFragment())
            }
        }

        // Set default selected item
        bottomNavigation.show(1)
        replaceFragment(HomeFragment())
    }

    private fun replaceFragment(fragment: Fragment) {
        supportFragmentManager
            .beginTransaction()
            .replace(R.id.fragment, fragment) // Make sure ID matches your XML
            .commit()
    }
}