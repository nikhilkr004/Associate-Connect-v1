package com.example.associateconnect.OnboardingFragments

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.example.associateconnect.DialogUtils
import com.example.associateconnect.R
import com.example.associateconnect.data.model.EducationInfo
import com.example.associateconnect.data.model.ProfessionalInfo
import com.example.associateconnect.databinding.FragmentProfessionalDetailsBinding
import com.example.associateconnect.ui.activity.onboarding.OnboardingViewModel
import com.example.associateconnect.utils.Resource
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

class ProfessionalDetailsFragment : Fragment() {
    private lateinit var binding: FragmentProfessionalDetailsBinding
    private lateinit var viewModel: OnboardingViewModel

    // Qualification Data (Local state for dialogs/validation before sync)
    private var qualificationName: String = ""
    
    // Specialization Data
    private val selectedSpecializations = mutableListOf<String>()

    // Current Upload Context
    private var currentUploadType = "" // "QUALIFICATION" or SPECIALIZATION_NAME
    private var activeEditText: TextInputEditText? = null
    private var activeDialogTextView: TextView? = null

    // File Picker
    private val pickPdfLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            // Persist permission
            try {
                requireContext().contentResolver.takePersistableUriPermission(
                    it,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (e: Exception) {
                // Log.e("PDF", "Failed to take persistable permission: ${e.message}")
            }

            if (currentUploadType == "QUALIFICATION") {
                viewModel.uploadEducationCertificate(it)
                activeDialogTextView?.text = "Uploading..."
            } else {
                viewModel.uploadSpecializationCertificate(it, currentUploadType)
                activeEditText?.setText("Uploading...")
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentProfessionalDetailsBinding.inflate(inflater, container, false)
        viewModel = ViewModelProvider(requireActivity())[OnboardingViewModel::class.java]
        
        setupListeners()
        observeViewModel()
        
        return binding.root
    }

    private fun setupListeners() {
        binding.etHighestQualification.setOnClickListener {
            showQualificationDialog()
        }

        binding.etSpecialization.setOnClickListener {
            showSpecializationSelectionDialog()
        }
    }

    private fun observeViewModel() {
        viewModel.advisorData.observe(viewLifecycleOwner) { resource ->
            resource.data?.let { data ->
                val profInfo = data.professionalInfo
                val eduInfo = data.educationInfo
                
                // Pre-fill UI if empty (to avoid overwriting user edits if fragment recreates? 
                // Actually ViewModel holds truth, so we should update UI to match ViewModel)
                if (binding.etDesignation.text.isNullOrEmpty()) binding.etDesignation.setText(profInfo.designation)
                if (binding.etDepartment.text.isNullOrEmpty()) binding.etDepartment.setText(profInfo.department)
                if (binding.etEmployeeId.text.isNullOrEmpty()) binding.etEmployeeId.setText(profInfo.employeeId)
                if (binding.etExperience.text.isNullOrEmpty() && profInfo.experience > 0) binding.etExperience.setText(profInfo.experience.toString())
                if (binding.etBio.text.isNullOrEmpty()) binding.etBio.setText(profInfo.bio)
                if (binding.etOfficeLocation.text.isNullOrEmpty()) binding.etOfficeLocation.setText(profInfo.officeLocation)
                if (binding.etUniversity.text.isNullOrEmpty()) binding.etUniversity.setText(eduInfo.university)

                // Sync local state
                qualificationName = eduInfo.highestQualification
                if (qualificationName.isNotEmpty()) {
                    binding.etHighestQualification.setText(qualificationName)
                }

                selectedSpecializations.clear()
                selectedSpecializations.addAll(profInfo.specializations)
                if (selectedSpecializations.isNotEmpty()) {
                    binding.etSpecialization.setText("${selectedSpecializations.size} Selected")
                }
            }
        }

        viewModel.uploadStatus.observe(viewLifecycleOwner) { resource ->
            when (resource) {
                is Resource.Loading -> {
                   // Optional: Show toast or progress
                }
                is Resource.Success -> {
                    Toast.makeText(requireContext(), resource.data ?: "Upload Complete", Toast.LENGTH_SHORT).show()
                    // Update Dialog UI if open
                    if (currentUploadType == "QUALIFICATION") {
                         activeDialogTextView?.text = "Certificate Uploaded"
                         activeDialogTextView?.setTextColor(ContextCompat.getColor(requireContext(), R.color.green))
                    } else {
                         activeEditText?.setText("Certificate Uploaded")
                         activeEditText?.setCompoundDrawablesWithIntrinsicBounds(0, 0, R.drawable.check_circle, 0)
                         activeEditText?.compoundDrawableTintList = ContextCompat.getColorStateList(requireContext(), R.color.green)
                    }
                }
                is Resource.Error -> {
                    Toast.makeText(requireContext(), "Upload Failed: ${resource.toString()}", Toast.LENGTH_SHORT).show()
                    if (currentUploadType == "QUALIFICATION") {
                        activeDialogTextView?.text = "Upload Failed"
                        activeDialogTextView?.setTextColor(ContextCompat.getColor(requireContext(), R.color.red))
                    } else {
                        activeEditText?.setText("Upload Failed")
                    }
                }
            }
        }
    }

    private fun showQualificationDialog() {
        val dialog = BottomSheetDialog(requireContext())
        dialog.setContentView(R.layout.dialog_qualification)

        val etName = dialog.findViewById<TextInputEditText>(R.id.etQualificationName)
        val btnUpload = dialog.findViewById<Button>(R.id.btnUploadCertificate)
        val tvFileName = dialog.findViewById<TextView>(R.id.tvFileName)
        val btnCancel = dialog.findViewById<TextView>(R.id.btnCancel)
        val btnSave = dialog.findViewById<TextView>(R.id.btnSave)

        etName?.setText(qualificationName)
        
        // Check ViewModel for existing URL status
        val currentUrl = viewModel.advisorData.value?.data?.educationInfo?.highestQualificationUrl
        if (!currentUrl.isNullOrEmpty()) {
            tvFileName?.text = "Certificate Uploaded"
            tvFileName?.setTextColor(ContextCompat.getColor(requireContext(), R.color.green))
        }

        btnUpload?.setOnClickListener {
            currentUploadType = "QUALIFICATION"
            activeDialogTextView = tvFileName
            pickPdfLauncher.launch(arrayOf("application/pdf"))
        }

        btnCancel?.setOnClickListener { dialog.dismiss() }

        btnSave?.setOnClickListener {
            val name = etName?.text.toString().trim()
            if (name.isEmpty()) {
                Toast.makeText(requireContext(), "Enter Qualification Name", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            // Check ViewModel if URL exists
            val uploadedUrl = viewModel.advisorData.value?.data?.educationInfo?.highestQualificationUrl
            if (uploadedUrl.isNullOrEmpty()) {
                Toast.makeText(requireContext(), "Upload Certificate to continue", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            
            qualificationName = name
            binding.etHighestQualification.setText(name)
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun showSpecializationSelectionDialog() {
        val dialog = BottomSheetDialog(requireContext())
        dialog.setContentView(R.layout.dialog_specialization_selection)

        dialog.setOnShowListener {
            val bottomSheet = dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
            bottomSheet?.let { sheet ->
                val behavior = BottomSheetBehavior.from(sheet)
                sheet.layoutParams.height = (resources.displayMetrics.heightPixels * 0.8).toInt()
                behavior.state = BottomSheetBehavior.STATE_EXPANDED
                behavior.skipCollapsed = true
            }
        }

        val chipContainer = dialog.findViewById<LinearLayout>(R.id.chipContainer) ?: return
        val tvCount = dialog.findViewById<TextView>(R.id.tvSelectionCount)
        val btnCancel = dialog.findViewById<TextView>(R.id.btnCancel)
        val btnNext = dialog.findViewById<TextView>(R.id.btnNext)
        
        btnNext?.text = "Save"
        
        // Use temp list for checkboxes
        val tempSelectedSpecs = mutableListOf<String>()
        val data = viewModel.advisorData.value?.data
        val existingSpecs = data?.professionalInfo?.specializations ?: emptyList()
        val existingUrls = data?.professionalInfo?.specializationUrls ?: emptyMap()
        
        tempSelectedSpecs.addAll(existingSpecs)

        tvCount?.text = "Selected ${tempSelectedSpecs.size}/8"
        
        val sortedSpecializations = DialogUtils.ADVISOR_ALL_SPECIALIZATIONS.sortedByDescending { 
            tempSelectedSpecs.contains(it) 
        }

        sortedSpecializations.forEach { spec ->
            val itemView = LayoutInflater.from(requireContext()).inflate(R.layout.item_specialization_row, chipContainer, false)
            val checkBox = itemView.findViewById<CheckBox>(R.id.cbSpecialization)
            val tilUpload = itemView.findViewById<TextInputLayout>(R.id.tilUpload)
            val etUpload = itemView.findViewById<TextInputEditText>(R.id.etUpload)

            checkBox.text = spec
            checkBox.isChecked = tempSelectedSpecs.contains(spec)
            tilUpload.visibility = if (checkBox.isChecked) View.VISIBLE else View.GONE

            if (checkBox.isChecked) {
                 if (existingUrls.containsKey(spec)) {
                    etUpload.setText("Certificate Uploaded")
                    etUpload.setCompoundDrawablesWithIntrinsicBounds(0, 0, R.drawable.check_circle, 0)
                    etUpload.compoundDrawableTintList = ContextCompat.getColorStateList(requireContext(), R.color.green)
                 } else {
                     etUpload.setText("")
                     etUpload.setCompoundDrawablesWithIntrinsicBounds(0, 0, R.drawable.upload_icon, 0)
                     etUpload.compoundDrawableTintList = ContextCompat.getColorStateList(requireContext(), R.color.gray)
                 }
            }

            checkBox.setOnCheckedChangeListener { _, isChecked ->
                if (isChecked) {
                    if (tempSelectedSpecs.size >= 8) {
                        checkBox.isChecked = false
                        Toast.makeText(requireContext(), "Max 8 allowed", Toast.LENGTH_SHORT).show()
                    } else {
                        tempSelectedSpecs.add(spec)
                        tilUpload.visibility = View.VISIBLE
                    }
                } else {
                    tempSelectedSpecs.remove(spec)
                    tilUpload.visibility = View.GONE
                }
                tvCount?.text = "Selected ${tempSelectedSpecs.size}/8"
            }

            etUpload.setOnClickListener {
                currentUploadType = spec
                activeEditText = etUpload
                pickPdfLauncher.launch(arrayOf("application/pdf"))
            }

            chipContainer.addView(itemView)
        }

        btnCancel?.setOnClickListener { dialog.dismiss() }

        btnNext?.setOnClickListener {
            if (tempSelectedSpecs.isEmpty()) {
                Toast.makeText(requireContext(), "Select at least 1", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            
            // Validate uploads
            val currentUrls = viewModel.advisorData.value?.data?.professionalInfo?.specializationUrls ?: emptyMap()
            val missing = tempSelectedSpecs.any { !currentUrls.containsKey(it) }
            
            if (missing) {
                Toast.makeText(requireContext(), "Upload certificates for all selected", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            
            selectedSpecializations.clear()
            selectedSpecializations.addAll(tempSelectedSpecs)
            binding.etSpecialization.setText("${selectedSpecializations.size} Selected")
            dialog.dismiss()
        }

        dialog.show()
    }

    fun saveData(): Boolean {
        if (!validateForm()) return false

        // Collect Data
        val professionalInfo = ProfessionalInfo(
            designation = binding.etDesignation.text.toString().trim(),
            department = binding.etDepartment.text.toString().trim(),
            employeeId = binding.etEmployeeId.text.toString().trim(),
            experience = binding.etExperience.text.toString().toIntOrNull() ?: 0,
            bio = binding.etBio.text.toString().trim(),
            officeLocation = binding.etOfficeLocation.text.toString().trim(),
            specializations = selectedSpecializations,
            // Filter URLs to only include selected
            specializationUrls = viewModel.advisorData.value?.data?.professionalInfo?.specializationUrls?.filterKeys { selectedSpecializations.contains(it) } ?: emptyMap()
        )
        
        val educationInfo = viewModel.advisorData.value?.data?.educationInfo?.copy(
            highestQualification = qualificationName,
            university = binding.etUniversity.text.toString().trim()
            // URL already updated in ViewModel
        ) ?: EducationInfo()

        // Update ViewModel
        viewModel.updateProfessionalInfo(professionalInfo)
        viewModel.updateEducationInfo(educationInfo)
        
        return true
    }

    private fun validateForm(): Boolean {
        if (binding.etDesignation.text.isNullOrEmpty()) { 
            binding.etDesignation.error = "Required"; return false 
        }
        if (binding.etDepartment.text.isNullOrEmpty()) { 
             binding.etDepartment.error = "Required"; return false 
        }
        if (binding.etEmployeeId.text.isNullOrEmpty()) { 
             binding.etEmployeeId.error = "Required"; return false 
        }
        if (binding.etExperience.text.isNullOrEmpty()) { 
             binding.etExperience.error = "Required"; return false 
        }
        if (qualificationName.isEmpty()) { 
             Toast.makeText(requireContext(), "Select Qualification", Toast.LENGTH_SHORT).show(); return false 
        }
        val eduUrl = viewModel.advisorData.value?.data?.educationInfo?.highestQualificationUrl
        if (eduUrl.isNullOrEmpty()) {
             Toast.makeText(requireContext(), "Upload Qualification Certificate", Toast.LENGTH_SHORT).show(); return false
        }
        if (selectedSpecializations.isEmpty()) { 
             Toast.makeText(requireContext(), "Select Specialization", Toast.LENGTH_SHORT).show(); return false 
        }
        if (binding.etUniversity.text.isNullOrEmpty()) { 
             binding.etUniversity.error = "Required"; return false 
        }
        if (binding.etOfficeLocation.text.isNullOrEmpty()) { 
             binding.etOfficeLocation.error = "Required"; return false 
        }
        if (binding.etBio.text.isNullOrEmpty()) { 
             binding.etBio.error = "Required"; return false 
        }
        return true
    }
}
