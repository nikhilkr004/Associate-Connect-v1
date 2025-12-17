package com.example.associateconnect.OnboardingFragments

import android.app.Dialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.example.associateconnect.DataClass.AdvisorDataClass
import com.example.associateconnect.DialogUtils
import com.example.associateconnect.PreferencesHelper.PreferencesHelper
import com.example.associateconnect.R
import com.example.associateconnect.databinding.FragmentProfessionalDetailsBinding
import com.example.associateconnect.databinding.DialogQualificationBinding
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.storage.FirebaseStorage
import java.util.UUID

class ProfessionalDetailsFragment : Fragment() {
    private lateinit var binding: FragmentProfessionalDetailsBinding
    private lateinit var preferencesHelper: PreferencesHelper
    private val storageRef = FirebaseStorage.getInstance().reference

    // Qualification Data
    private var qualificationName: String = ""
    private var qualificationUri: Uri? = null
    private var qualificationUrl: String = ""

    // Specialization Data
    private val selectedSpecializations = mutableListOf<String>()
    private val specializationUris = mutableMapOf<String, Uri>()
    private val specializationUrls = mutableMapOf<String, String>()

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
                Log.e("PDF", "Failed to take persistable permission: ${e.message}")
            }

            if (currentUploadType == "QUALIFICATION") {
                qualificationUri = it
                activeDialogTextView?.text = getFileName(it)
                activeDialogTextView?.setTextColor(resources.getColor(R.color.black, null))
            } else {
                // It's a specialization
                specializationUris[currentUploadType] = it
                
                // Update specific dynamic view in BottomSheet
                activeEditText?.let { et ->
                    et.setText(getFileName(it))
                    et.setCompoundDrawablesWithIntrinsicBounds(0, 0, R.drawable.check_circle, 0)
                    et.compoundDrawableTintList = ContextCompat.getColorStateList(requireContext(), R.color.green)
                }
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentProfessionalDetailsBinding.inflate(inflater, container, false)
        preferencesHelper = PreferencesHelper(requireContext())
        
        setupListeners()
        preFillData()
        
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

    private fun preFillData() {
        val existingData = preferencesHelper.getAdvisorData()
        existingData?.let { data ->
            binding.etDesignation.setText(data.professionalInfo.designation)
            binding.etDepartment.setText(data.professionalInfo.department)
            binding.etEmployeeId.setText(data.professionalInfo.employeeId)
            binding.etExperience.setText(if (data.professionalInfo.experience > 0) data.professionalInfo.experience.toString() else "")
            
            // Qualification
            qualificationName = data.educationInfo.highestQualification
            qualificationUrl = data.educationInfo.highestQualificationUrl
            binding.etHighestQualification.setText(qualificationName)

            // Specialization
            selectedSpecializations.clear()
            selectedSpecializations.addAll(data.professionalInfo.specializations)
            specializationUrls.clear()
            specializationUrls.putAll(data.professionalInfo.specializationUrls)
            
            if (selectedSpecializations.isNotEmpty()) {
                binding.etSpecialization.setText("${selectedSpecializations.size} Selected")
            }

            binding.etUniversity.setText(data.educationInfo.university)
            binding.etBio.setText(data.professionalInfo.bio)
            binding.etOfficeLocation.setText(data.professionalInfo.officeLocation)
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
        if (qualificationUri != null) {
            tvFileName?.text = getFileName(qualificationUri!!)
            tvFileName?.setTextColor(resources.getColor(R.color.black, null))
        } else if (qualificationUrl.isNotEmpty()) {
            tvFileName?.text = "Certificate Uploaded"
            tvFileName?.setTextColor(resources.getColor(R.color.green, null))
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
            if (qualificationUri == null && qualificationUrl.isEmpty()) {
                Toast.makeText(requireContext(), "Upload Certificate", Toast.LENGTH_SHORT).show()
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

        // Force 80% Height
        dialog.setOnShowListener {
            val bottomSheet = dialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
            bottomSheet?.let { sheet ->
                val behavior = BottomSheetBehavior.from(sheet)
                val layoutParams = sheet.layoutParams
                layoutParams.height = (resources.displayMetrics.heightPixels * 0.8).toInt()
                sheet.layoutParams = layoutParams
                behavior.state = BottomSheetBehavior.STATE_EXPANDED
                behavior.skipCollapsed = true
            }
        }

        val chipContainer = dialog.findViewById<LinearLayout>(R.id.chipContainer) ?: return
        val tvCount = dialog.findViewById<TextView>(R.id.tvSelectionCount)
        val btnCancel = dialog.findViewById<TextView>(R.id.btnCancel)
        val btnNext = dialog.findViewById<TextView>(R.id.btnNext)
        
        btnNext?.text = "Save"

        val tempSelectedSpecs = mutableListOf<String>()
        tempSelectedSpecs.addAll(selectedSpecializations)
        
        // Temporary storage for logic within dialog before saving
        // We need to manipulate 'specializationUris' directly? No, better to use temp until save?
        // But the File Picker callback writes to global `specializationUris`. 
        // We will stick to using the global `specializationUris` but clean them up if user Cancels?
        // Actually, if user cancels, we should revert. 
        // For simplicity: We keep writes to global but only `saveData` uses `selectedSpecializations`.
        // If user uploads but cancels, the URI stays in map but is ignored because the spec isn't in `selectedSpecializations`.

        tvCount?.text = "Selected ${tempSelectedSpecs.size}/8"

        // Sort: Selected first, then alphabetical (or original order)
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
            
            // Initial Visibility
            tilUpload.visibility = if (checkBox.isChecked) View.VISIBLE else View.GONE

            // Initial File Status
            if (checkBox.isChecked) {
                if (specializationUris.containsKey(spec)) {
                    etUpload.setText(getFileName(specializationUris[spec]!!))
                    etUpload.setCompoundDrawablesWithIntrinsicBounds(0, 0, R.drawable.check_circle, 0)
                    etUpload.compoundDrawableTintList = ContextCompat.getColorStateList(requireContext(), R.color.green)
                } else if (specializationUrls.containsKey(spec)) {
                    etUpload.setText("Certificate Uploaded")
                    etUpload.setCompoundDrawablesWithIntrinsicBounds(0, 0, R.drawable.check_circle, 0)
                    etUpload.compoundDrawableTintList = ContextCompat.getColorStateList(requireContext(), R.color.green)
                } else {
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
            
            // Validate all selected have files
            var allFilesPresent = true
            for (spec in tempSelectedSpecs) {
                if (!specializationUris.containsKey(spec) && !specializationUrls.containsKey(spec)) {
                    allFilesPresent = false
                    break
                }
            }

            if (!allFilesPresent) {
                Toast.makeText(requireContext(), "Upload certificate for all selected specializations", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            
            selectedSpecializations.clear()
            selectedSpecializations.addAll(tempSelectedSpecs)
            
            binding.etSpecialization.setText("${selectedSpecializations.size} Selected")
            
            dialog.dismiss()
        }

        dialog.show()
    }

    // Removed showSpecializationUploadDialog()

    private fun getFileName(uri: Uri): String {
        var name = "File"
        requireContext().contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex("_display_name") // android.provider.OpenableColumns.DISPLAY_NAME
            if (cursor.moveToFirst() && nameIndex != -1) {
                name = cursor.getString(nameIndex)
            }
        }
        return name
    }

    fun saveData(): Boolean {
        if (!validateForm()) return false

        if (qualificationUri != null || specializationUris.isNotEmpty()) {
            uploadFilesAndSave()
            return false // Block pending upload
        }

        val existingData = preferencesHelper.getAdvisorData() ?: AdvisorDataClass()
        val updatedData = existingData.copy(
            professionalInfo = existingData.professionalInfo.copy(
                designation = binding.etDesignation.text.toString().trim(),
                department = binding.etDepartment.text.toString().trim(),
                employeeId = binding.etEmployeeId.text.toString().trim(),
                experience = binding.etExperience.text.toString().toIntOrNull() ?: 0,
                bio = binding.etBio.text.toString().trim(),
                officeLocation = binding.etOfficeLocation.text.toString().trim(),
                specializations = selectedSpecializations,
                specializationUrls = specializationUrls.filterKeys { selectedSpecializations.contains(it) } // Only save valid URLs
            ),
            educationInfo = existingData.educationInfo.copy(
                highestQualification = qualificationName,
                highestQualificationUrl = qualificationUrl,
                university = binding.etUniversity.text.toString().trim()
            )
        )
        preferencesHelper.saveAdvisorData(updatedData)
        return true
    }
    
    // Helper to upload everything pending
    private fun uploadFilesAndSave() {
        Log.d("Upload", "Starting uploadFilesAndSave")
        DialogUtils.showLoadingDialog(requireContext(), "Uploading Certificates...")
        
        val currentUser = FirebaseAuth.getInstance().currentUser
        if (currentUser == null) {
            DialogUtils.hideLoadingDialog()
            Toast.makeText(requireContext(), "User not logged in!", Toast.LENGTH_SHORT).show()
            Log.e("Upload", "User is null")
            return
        }
        val userId = currentUser.uid
        
        var uploadCount = 0
        val totalToUpload = (if (qualificationUri != null) 1 else 0) + specializationUris.size
        
        Log.d("Upload", "Total to upload: $totalToUpload")

        if (totalToUpload == 0) {
            DialogUtils.hideLoadingDialog()
            return
        }

        // 1. Upload Qualification
        if (qualificationUri != null) {
            Log.d("Upload", "Uploading Qualification")
            val ref = storageRef.child("advisors/$userId/documents/qualification_${System.currentTimeMillis()}.pdf")
            ref.putFile(qualificationUri!!)
                .continueWithTask { task -> 
                    if (!task.isSuccessful) throw task.exception!!
                    ref.downloadUrl
                }
                .addOnSuccessListener { uri ->
                    Log.d("Upload", "Qualification Uploaded: $uri")
                    qualificationUrl = uri.toString()
                    qualificationUri = null // Mark done
                    uploadCount++
                    checkUploadCompletion(uploadCount, totalToUpload)
                }
                .addOnFailureListener { e ->
                    Log.e("Upload", "Qualification Failed", e)
                    DialogUtils.hideLoadingDialog()
                    Toast.makeText(requireContext(), "Failed to upload Qualification: ${e.message}", Toast.LENGTH_SHORT).show()
                }
        }

        // 2. Upload Specializations
        val pendingSpecs = HashMap(specializationUris)
        
        pendingSpecs.forEach { (name, uri) ->
            Log.d("Upload", "Uploading Spec: $name")
            val ref = storageRef.child("advisors/$userId/documents/spec_${name.replace(" ", "_")}_${System.currentTimeMillis()}.pdf")
            ref.putFile(uri)
                .continueWithTask { task ->
                    if (!task.isSuccessful) throw task.exception!!
                    ref.downloadUrl
                }
                .addOnSuccessListener { downloadUrl ->
                    Log.d("Upload", "Spec $name Uploaded: $downloadUrl")
                    specializationUrls[name] = downloadUrl.toString()
                    specializationUris.remove(name) // Remove from original map
                    uploadCount++
                    checkUploadCompletion(uploadCount, totalToUpload)
                }
                .addOnFailureListener { e ->
                    Log.e("Upload", "Spec $name Failed", e)
                    DialogUtils.hideLoadingDialog()
                    Toast.makeText(requireContext(), "Failed to upload $name", Toast.LENGTH_SHORT).show()
                }
        }
    }

    private fun checkUploadCompletion(current: Int, total: Int) {
        Log.d("Upload", "Progress: $current/$total")
        if (current >= total) {
             DialogUtils.hideLoadingDialog()
             Toast.makeText(requireContext(), "Uploads Complete! Click Next again to save.", Toast.LENGTH_LONG).show()
             // Auto-save to prefs to be safe, though navigation requires click
             saveData() 
        }
    }

    private fun validateForm(): Boolean {
        if (binding.etDesignation.text.isNullOrEmpty()) { 
            binding.etDesignation.error = "Designation is required"
            binding.etDesignation.requestFocus()
            Toast.makeText(requireContext(), "Designation is required", Toast.LENGTH_SHORT).show()
            return false 
        }
        
        if (binding.etDepartment.text.isNullOrEmpty()) { 
            binding.etDepartment.error = "Department is required"
            binding.etDepartment.requestFocus()
            Toast.makeText(requireContext(), "Department is required", Toast.LENGTH_SHORT).show()
            return false 
        }
        
        if (binding.etEmployeeId.text.isNullOrEmpty()) { 
            binding.etEmployeeId.error = "Employee ID is required"
            binding.etEmployeeId.requestFocus()
            Toast.makeText(requireContext(), "Employee ID is required", Toast.LENGTH_SHORT).show()
            return false 
        }
        
        if (binding.etExperience.text.isNullOrEmpty()) { 
            binding.etExperience.error = "Experience is required"
            binding.etExperience.requestFocus()
            Toast.makeText(requireContext(), "Experience is required", Toast.LENGTH_SHORT).show()
            return false 
        }
        
        if (qualificationName.isEmpty()) { 
            binding.etHighestQualification.error = "Qualification is required" 
            Toast.makeText(requireContext(), "Please select Highest Qualification", Toast.LENGTH_SHORT).show()
            return false 
        } else {
             binding.etHighestQualification.error = null 
        }

        // Validate Qualification Certificate
        if (qualificationUri == null && qualificationUrl.isEmpty()) {
            Toast.makeText(requireContext(), "Please upload Qualification Certificate", Toast.LENGTH_SHORT).show()
            return false
        }

        if (selectedSpecializations.isEmpty()) { 
            binding.etSpecialization.error = "Specialization is required" 
            Toast.makeText(requireContext(), "Please select at least one Specialization", Toast.LENGTH_SHORT).show()
            return false 
        } else { 
            binding.etSpecialization.error = null 
        }
        
        // Validate Specialization Certificates
        val missingUploads = selectedSpecializations.any { !specializationUrls.containsKey(it) && !specializationUris.containsKey(it) }
        if (missingUploads) {
            Toast.makeText(requireContext(), "Please upload certificates for all selected specializations", Toast.LENGTH_SHORT).show()
            return false
        }

        if (binding.etUniversity.text.isNullOrEmpty()) { 
            binding.etUniversity.error = "University is required"
            binding.etUniversity.requestFocus()
            Toast.makeText(requireContext(), "University is required", Toast.LENGTH_SHORT).show()
            return false 
        }

        if (binding.etOfficeLocation.text.isNullOrEmpty()) { 
            binding.etOfficeLocation.error = "Office Address is required"
            binding.etOfficeLocation.requestFocus()
            Toast.makeText(requireContext(), "Office Address is required", Toast.LENGTH_SHORT).show()
            return false 
        }

        if (binding.etBio.text.isNullOrEmpty()) { 
            binding.etBio.error = "Bio is required"
            binding.etBio.requestFocus()
            Toast.makeText(requireContext(), "Bio is required", Toast.LENGTH_SHORT).show()
            return false 
        }

        return true
    }
}
