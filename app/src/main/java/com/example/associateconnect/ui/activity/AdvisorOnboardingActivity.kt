package com.example.associateconnect.ui.activity

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.ViewModelProvider
import com.example.associateconnect.MainActivity
import com.example.associateconnect.OnboardingFragments.AvailabilityFragment
import com.example.associateconnect.OnboardingFragments.AvailabilitySlotsFragment
import com.example.associateconnect.OnboardingFragments.PersonalDetailsFragment
import com.example.associateconnect.OnboardingFragments.PricingFragment
import com.example.associateconnect.OnboardingFragments.ProfessionalDetailsFragment
import com.example.associateconnect.R
import com.example.associateconnect.databinding.ActivityAdvisorOnboardingBinding
import com.example.associateconnect.ui.activity.onboarding.OnboardingViewModel
import com.example.associateconnect.ui.activity.onboarding.OnboardingViewModelFactory
import com.example.associateconnect.utils.Resource

class AdvisorOnboardingActivity : AppCompatActivity() {
    private val binding by lazy {
        ActivityAdvisorOnboardingBinding.inflate(layoutInflater)
    }

    private lateinit var viewModel: OnboardingViewModel
    private var currentStep = 1
    private val totalSteps = 6
    private var isFinalSubmission = false

    companion object {
        private const val TAG = "AdvisorOnboarding"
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

        // Initialize ViewModel
        val factory = OnboardingViewModelFactory(application)
        viewModel = ViewModelProvider(this, factory)[OnboardingViewModel::class.java]

        setupClickListeners()
        observeViewModel()
        
        // Start flow
        viewModel.startOnboarding()
    }

    private fun observeViewModel() {
        viewModel.advisorData.observe(this) { resource ->
            when (resource) {
                is Resource.Loading -> {
                     com.example.associateconnect.DialogUtils.showLoadingDialog(this, "Loading...")
                }
                is Resource.Success -> {
                    com.example.associateconnect.DialogUtils.hideLoadingDialog()
                    // Initial load done, if just starting
                    if (supportFragmentManager.findFragmentById(R.id.fragment_container) == null) {
                        loadStepFragment(currentStep)
                        updateUI()
                    }
                }
                is Resource.Error -> {
                    com.example.associateconnect.DialogUtils.hideLoadingDialog()
//                    Toast.makeText(this, "Error: ${resource.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }

        viewModel.saveResult.observe(this) { resource ->
             when (resource) {
                is Resource.Loading -> {
                    binding.btnNext.text = "Saving..."
                    binding.btnNext.isEnabled = false
                }
                is Resource.Success -> {
                    binding.btnNext.isEnabled = true
                    if (isFinalSubmission) {
                        Toast.makeText(this, "Profile Completed!", Toast.LENGTH_SHORT).show()
                        startActivity(Intent(this, MainActivity::class.java))
                        finish()
                    }
                }
                is Resource.Error -> {
                    binding.btnNext.isEnabled = true
                    binding.btnNext.text = "Submit Profile"
                    Toast.makeText(this, "Save Failed: ${resource}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun setupClickListeners() {
        binding.btnNext.setOnClickListener {
            if (validateCurrentStep()) {
                if (currentStep < totalSteps) {
                    // Auto-save current progress
                    isFinalSubmission = false
                    viewModel.saveData()
                    
                    currentStep++
                    loadStepFragment(currentStep)
                    updateUI()
                } else {
                    isFinalSubmission = true
                    viewModel.saveData()
                }
            }
        }

        binding.btnPrevious.setOnClickListener {
            if (currentStep > 1) {
                currentStep--
                loadStepFragment(currentStep)
                updateUI()
            }
        }

        // Toolbar Back Button
        val toolbarBinding = com.example.associateconnect.databinding.LayoutToolbarBinding.bind(binding.toolbar.root)
        toolbarBinding.btnBack.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }
    }
    private fun loadStepFragment(step: Int) {
        val fragment = when (step) {
            1 -> PersonalDetailsFragment()
            2 -> ProfessionalDetailsFragment()
            3 -> com.example.associateconnect.OnboardingFragments.SocialAndAwardsFragment()
            4 -> AvailabilityFragment()
            5 -> AvailabilitySlotsFragment()
            6 -> PricingFragment()
            else -> PersonalDetailsFragment()
        }

        supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, fragment)
            .commit()
    }

    private fun validateCurrentStep(): Boolean {
        val currentFragment = supportFragmentManager.findFragmentById(R.id.fragment_container)
        
        return when (currentFragment) {
            is PersonalDetailsFragment -> currentFragment.saveData()
            is ProfessionalDetailsFragment -> currentFragment.saveData()
            is com.example.associateconnect.OnboardingFragments.SocialAndAwardsFragment -> currentFragment.saveData()
            is AvailabilityFragment -> currentFragment.saveData()
            is AvailabilitySlotsFragment -> currentFragment.saveData()
            is PricingFragment -> currentFragment.saveData()
            else -> true
        }
    }

    private fun updateUI() {
        // Update Step Indicators
        updateStepIndicator(binding.step1Indicator, 1)
        updateStepIndicator(binding.step2Indicator, 2)
        updateStepIndicator(binding.step3Indicator, 3)
        updateStepIndicator(binding.step4Indicator, 4)
        updateStepIndicator(binding.step5Indicator, 5)
        updateStepIndicator(binding.step6Indicator, 6)

        // Update Title
        binding.stepTitle.text = when (currentStep) {
            1 -> "Personal Details"
            2 -> "Professional Details"
            3 -> "Social & Awards"
            4 -> "Availability Configuration"
            5 -> "Set Availability Slots"
            6 -> "Set Advising Fees"
            else -> "Onboarding"
        }

        // Update Buttons
        binding.btnPrevious.visibility = if (currentStep == 1) View.GONE else View.VISIBLE
        binding.btnNext.text = if (currentStep == totalSteps) "Submit Profile" else "Next"
    }

    private fun updateStepIndicator(view: android.widget.TextView, step: Int) {
        if (currentStep >= step) {
            view.setBackgroundResource(R.drawable.step_indicator_active)
            view.setTextColor(android.graphics.Color.WHITE)
        } else {
            view.setBackgroundResource(R.drawable.step_indicator_inactive)
            view.setTextColor(android.graphics.Color.parseColor("#666666"))
        }
    }
}