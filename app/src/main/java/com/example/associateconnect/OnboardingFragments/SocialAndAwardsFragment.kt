package com.example.associateconnect.OnboardingFragments

import android.app.DatePickerDialog
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.bumptech.glide.Glide
import com.example.associateconnect.R
import com.example.associateconnect.data.model.Award
import com.example.associateconnect.data.model.Resources
import com.example.associateconnect.databinding.DialogAddAwardBinding
import com.example.associateconnect.databinding.FragmentSocialAndAwardsBinding
import com.example.associateconnect.ui.activity.onboarding.OnboardingViewModel
import com.example.associateconnect.ui.adapters.AwardsAdapter
import com.example.associateconnect.utils.Resource
import com.google.android.material.bottomsheet.BottomSheetDialog
import java.util.Calendar

class SocialAndAwardsFragment : Fragment() {

    private var _binding: FragmentSocialAndAwardsBinding? = null
    private val binding get() = _binding!!
    private lateinit var viewModel: OnboardingViewModel
    private lateinit var awardsAdapter: AwardsAdapter
    
    // Dialog state
    private var currentAwardImageUri: String = ""
    private var isUploading = false
    private var activeDialogBinding: DialogAddAwardBinding? = null

    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            uploadAwardImage(it)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSocialAndAwardsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewModel = ViewModelProvider(requireActivity())[OnboardingViewModel::class.java]
        
        setupRecyclerView()
        setupListeners()
        observeViewModel()
    }

    private fun setupRecyclerView() {
        awardsAdapter = AwardsAdapter(mutableListOf()) { award ->
            deleteAward(award)
        }
        binding.rvAwards.layoutManager = LinearLayoutManager(requireContext())
        binding.rvAwards.adapter = awardsAdapter
    }

    private fun setupListeners() {
        binding.btnAddAward.setOnClickListener {
            showAddAwardDialog()
        }
    }

    private fun observeViewModel() {
        viewModel.advisorData.observe(viewLifecycleOwner) { resource ->
            resource.data?.let { data ->
                // Social Links - Prefill if empty
                if (binding.etLinkedin.text.isNullOrEmpty()) binding.etLinkedin.setText(data.resources.linkedinProfile)
                if (binding.etTwitter.text.isNullOrEmpty()) binding.etTwitter.setText(data.resources.twitterProfile)
                if (binding.etInstagram.text.isNullOrEmpty()) binding.etInstagram.setText(data.resources.instagramProfile)

                // Awards
                awardsAdapter.updateList(data.professionalInfo.awards)
            }
        }
    }

    private fun showAddAwardDialog() {
        val dialog = BottomSheetDialog(requireContext())
        val dialogBinding = DialogAddAwardBinding.inflate(LayoutInflater.from(requireContext()))
        dialog.setContentView(dialogBinding.root)
        activeDialogBinding = dialogBinding

        currentAwardImageUri = "" // Reset
        isUploading = false

        dialogBinding.etAwardDate.setOnClickListener {
            showDatePicker(dialogBinding.etAwardDate)
        }

        dialogBinding.btnUploadImage.setOnClickListener {
            pickImageLauncher.launch("image/*")
        }

        dialogBinding.btnSaveAward.setOnClickListener {
            if (isUploading) {
                Toast.makeText(requireContext(), "Wait for image upload...", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            
            val name = dialogBinding.etAwardName.text.toString().trim()
            val issuer = dialogBinding.etAwardIssuer.text.toString().trim()
            val date = dialogBinding.etAwardDate.text.toString().trim()

            if (name.isEmpty() || issuer.isEmpty() || date.isEmpty()) {
                Toast.makeText(requireContext(), "Please fill all fields", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (currentAwardImageUri.isEmpty()) {
                 Toast.makeText(requireContext(), "Please upload certificate image", Toast.LENGTH_SHORT).show()
                 return@setOnClickListener
            }

            val newAward = Award(
                title = name,
                issuer = issuer,
                date = date,
                url = currentAwardImageUri
            )

            addAward(newAward)
            dialog.dismiss()
        }
        
        dialog.setOnDismissListener { activeDialogBinding = null }
        dialog.show()
    }

    private fun showDatePicker(editText: com.google.android.material.textfield.TextInputEditText) {
        val calendar = Calendar.getInstance()
        DatePickerDialog(
            requireContext(),
            { _, year, month, day ->
                editText.setText("$day/${month + 1}/$year")
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    private fun uploadAwardImage(uri: Uri) {
        val binding = activeDialogBinding ?: return
        isUploading = true
        binding.btnUploadImage.text = "Uploading..."
        binding.btnUploadImage.isEnabled = false

        // Show preview immediately using URI (even before upload needed? No, wait for upload)
        // Better to show upload progress.
        
        viewModel.uploadAwardImage(uri) { downloadUrl ->
            isUploading = false
            if (downloadUrl != null) {
                currentAwardImageUri = downloadUrl
                binding.btnUploadImage.text = "Image Uploaded"
                binding.btnUploadImage.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.check_circle, 0, 0, 0)
                
                Glide.with(this)
                    .load(downloadUrl)
                    .centerCrop()
                    .into(binding.imgAwardPreview)
            } else {
                binding.btnUploadImage.text = "Upload Failed"
                binding.btnUploadImage.isEnabled = true
                Toast.makeText(requireContext(), "Image Upload Failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun addAward(award: Award) {
        val currentData = viewModel.advisorData.value?.data ?: return
        val currentAwards = currentData.professionalInfo.awards.toMutableList()
        currentAwards.add(award)
        
        val newProfInfo = currentData.professionalInfo.copy(awards = currentAwards)
        viewModel.updateProfessionalInfo(newProfInfo)
    }

    private fun deleteAward(award: Award) {
        val currentData = viewModel.advisorData.value?.data ?: return
        val currentAwards = currentData.professionalInfo.awards.toMutableList()
        currentAwards.remove(award)
        
        val newProfInfo = currentData.professionalInfo.copy(awards = currentAwards)
        viewModel.updateProfessionalInfo(newProfInfo)
    }

    fun saveData(): Boolean {
        // Validation (e.g. valid URLs)
        val linkedin = binding.etLinkedin.text.toString().trim()
        val twitter = binding.etTwitter.text.toString().trim()
        val instagram = binding.etInstagram.text.toString().trim()

        // Update Resources
        val currentResources = viewModel.advisorData.value?.data?.resources ?: Resources()
        val newResources = currentResources.copy(
            linkedinProfile = linkedin,
            twitterProfile = twitter,
            instagramProfile = instagram
        )
        
        viewModel.updateResources(newResources)
        // Awards are already saved via addAward/deleteAward
        return true
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
