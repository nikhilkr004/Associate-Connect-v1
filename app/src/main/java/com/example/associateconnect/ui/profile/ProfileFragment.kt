package com.example.associateconnect.ui.profile

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.bumptech.glide.Glide
import com.example.associateconnect.R
import com.example.associateconnect.databinding.ActivityTermsConditionsBinding
import com.example.associateconnect.databinding.FragmentProfileBinding
import com.example.associateconnect.ui.activity.TermsConditionsActivity
import com.example.associateconnect.ui.wallet.WalletActivity
import com.example.associateconnect.ui.wallet.BankDetailsActivity
import com.example.associateconnect.utils.Resource
import com.google.firebase.auth.FirebaseAuth

class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!
    
    private lateinit var viewModel: ProfileViewModel

    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        android.util.Log.d("ProfileFragment", "📸 Image picker result: ${result.resultCode}")
        
        if (result.resultCode == Activity.RESULT_OK) {
            val data: Intent? = result.data
            val imageUri: Uri? = data?.data
            
            if (imageUri != null) {
                android.util.Log.d("ProfileFragment", "✅ Image URI received: $imageUri")
                viewModel.uploadProfileImage(imageUri)
            } else {
                android.util.Log.e("ProfileFragment", "❌ Image URI is null")
                Toast.makeText(requireContext(), "Failed to get image", Toast.LENGTH_SHORT).show()
            }
        } else {
            android.util.Log.w("ProfileFragment", "⚠️ Image picker cancelled or failed")
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        val factory = ProfileViewModelFactory(requireActivity().application)
        viewModel = ViewModelProvider(this, factory)[ProfileViewModel::class.java]

        setupClickListeners()
        observeViewModel()
    }

    private fun setupClickListeners() {
        // Edit Profile Image
        binding.ivEditImage.setOnClickListener {
            openImagePicker()
        }
        
        // Share Profile
        binding.btnShare.setOnClickListener {
            shareProfile()
        }
        
        // Account Settings
        binding.btnAccountSettings.setOnClickListener {
            val intent = Intent(requireContext(), com.example.associateconnect.ui.activity.AdvisorOnboardingActivity::class.java)
            startActivity(intent)
        }
        
        // Payment Method
        binding.btnPaymentMethod.setOnClickListener {
            // Navigate to Wallet Activity
            val intent = Intent(requireContext(), WalletActivity::class.java)
            startActivity(intent)
        }
        
        // Medical History
        binding.btnMedicalHistory.setOnClickListener {
            Toast.makeText(requireContext(), "Comming....", Toast.LENGTH_SHORT).show()
            // Navigate to Medical History
        }
        
        // Care Coordination
        binding.btnCareCoordination.setOnClickListener {
            Toast.makeText(requireContext(), "Comming....", Toast.LENGTH_SHORT).show()
            // Navigate to Care Coordination
        }
        
        // Favorite Doctors
        binding.btnFavoriteDoctors.setOnClickListener {
            Toast.makeText(requireContext(), "Working.....", Toast.LENGTH_SHORT).show()
            // Navigate to Favorite Doctors
        }
        
        // Add Account
        binding.btnAddAccount.setOnClickListener {
            val intent = Intent(requireContext(), com.example.associateconnect.ui.wallet.BankDetailsActivity::class.java)
            startActivity(intent)
        }
        
        // Help & Support
        binding.btnHelpSupport.setOnClickListener {
            val intent = Intent(requireContext(), com.example.associateconnect.ui.helpsupport.HelpSupportActivity::class.java)
            startActivity(intent)
        }
        
        // Logout
        binding.btnLogout.setOnClickListener {
            showLogoutDialog()
        }
        
        // Light Mood Switch
        // val sharedPrefs = requireContext().getSharedPreferences("AppPreferences", android.content.Context.MODE_PRIVATE)
        // val isLightMode = sharedPrefs.getBoolean("light_mode", false)
        // binding.switchLightMood.isChecked = isLightMode
        
        // binding.switchLightMood.setOnCheckedChangeListener { _, isChecked ->
        //     sharedPrefs.edit().putBoolean("light_mode", isChecked).apply()
        //     Toast.makeText(requireContext(), if (isChecked) "Light Mode Enabled" else "Light Mode Disabled", Toast.LENGTH_SHORT).show()
        //     // You can implement actual theme change here
        // }
        
        // Terms & Conditions
        binding.termAndCondition.setOnClickListener {
            val intent = Intent(requireContext(), TermsConditionsActivity::class.java)
            startActivity(intent)
        }

        // Privacy Policy
        binding.btnPrivacyPolicy.setOnClickListener {
            val intent = Intent(requireContext(), com.example.associateconnect.ui.activity.PrivacyPolicyActivity::class.java)
            startActivity(intent)
        }
    }

    private fun observeViewModel() {
        viewModel.advisorData.observe(viewLifecycleOwner) { resource ->
            when (resource) {
                is Resource.Loading -> {
                    android.util.Log.d("ProfileFragment", "🔄 Loading state...")
                    // Show loading if needed
                }
                is Resource.Success -> {
                    android.util.Log.d("ProfileFragment", "✅ Success state")
                    resource.data?.let { advisor ->
                        // Update Name
                        binding.tvName.text = advisor.basicInfo.name.ifEmpty { "Advisor Name" }
                        
                        // Update Email
                        binding.tvEmail.text = advisor.basicInfo.email.ifEmpty { "email@example.com" }
                        
                        // Update Profile Image
                        if (advisor.basicInfo.profileImage.isNotEmpty()) {
                            android.util.Log.d("ProfileFragment", "🖼️ Loading profile image: ${advisor.basicInfo.profileImage}")
                            Glide.with(requireContext())
                                .load(advisor.basicInfo.profileImage)
                                .placeholder(R.drawable.user)
                                .into(binding.ivProfileImage)
                            
                            // Show success toast if image was just uploaded
                            Toast.makeText(requireContext(), "Profile image updated!", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                is Resource.Error -> {
                    android.util.Log.e("ProfileFragment", "❌ Error: ${resource.message}")
                    Toast.makeText(requireContext(), "Error: ${resource.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun openImagePicker() {
        val intent = Intent()
        intent.type = "image/*"
        intent.action = Intent.ACTION_GET_CONTENT
        pickImageLauncher.launch(Intent.createChooser(intent, "Select Profile Image"))
    }

    private fun shareProfile() {
        val currentUserId = FirebaseAuth.getInstance().currentUser?.uid
        if (currentUserId != null) {
            val profileLink = "https://associateconnect.com/advisor/$currentUserId"
            
            val shareIntent = Intent(Intent.ACTION_SEND)
            shareIntent.type = "text/plain"
            shareIntent.putExtra(Intent.EXTRA_SUBJECT, "Check out my Advisor Profile")
            shareIntent.putExtra(Intent.EXTRA_TEXT, "Hey, check out my profile on Associate Connect!\n\n$profileLink")
            startActivity(Intent.createChooser(shareIntent, "Share via"))
        } else {
            Toast.makeText(requireContext(), "Error: Could not get profile link", Toast.LENGTH_SHORT).show()
        }
    }
    
    private fun showLogoutDialog() {
        AlertDialog.Builder(requireContext())
            .setTitle("Logout")
            .setMessage("Are you sure you want to logout?")
            .setPositiveButton("Yes") { _, _ ->
                performLogout()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
    
    private fun performLogout() {
        FirebaseAuth.getInstance().signOut()
        
        // Navigate to Login Activity
        val intent = Intent(requireContext(), com.example.associateconnect.ui.activity.PhoneNumberActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        requireActivity().finish()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        fun newInstance() = ProfileFragment()
    }
}