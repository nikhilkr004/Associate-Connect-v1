package com.example.associateconnect.ui.helpsupport

import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.associateconnect.DialogUtils
import com.example.associateconnect.R
import com.example.associateconnect.databinding.ActivityHelpSupportBinding
import com.example.associateconnect.ui.adapters.SelectedPhotosAdapter

class HelpSupportActivity : AppCompatActivity() {

    private lateinit var binding: ActivityHelpSupportBinding
    private val viewModel: HelpSupportViewModel by viewModels()
    
    private val selectedPhotoUris = mutableListOf<Uri>()
    private lateinit var photosAdapter: SelectedPhotosAdapter
    
    private val categories = listOf(
        "Payment & Wallet Issues",
        "Call & Connection Issues",
        "Booking & Scheduling Issues",
        "Profile & Account Issues",
        "App Performance Issues",
        "Notification Issues",
        "Report Inappropriate Behavior",
        "Feature Request",
        "Other"
    )
    
    private val photoPickerLauncher = registerForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) {
            selectedPhotoUris.addAll(uris)
            updatePhotosView()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHelpSupportBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        setupUI()
        setupListeners()
        observeViewModel()
    }
    
    private fun setupUI() {
        // Setup category dropdown
        val adapter = ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, categories)
        binding.actvCategory.setAdapter(adapter)
        
        // Setup photos RecyclerView
        photosAdapter = SelectedPhotosAdapter(selectedPhotoUris) { position ->
            selectedPhotoUris.removeAt(position)
            updatePhotosView()
        }
        binding.rvPhotos.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        binding.rvPhotos.adapter = photosAdapter
    }
    
    private fun setupListeners() {
        val toolbarBinding = com.example.associateconnect.databinding.LayoutToolbarBinding.bind(binding.toolbar.root)
        toolbarBinding.btnBack.setOnClickListener {
            finish()
        }
        
        binding.tvViewTickets.setOnClickListener {
            val intent = android.content.Intent(this, MyTicketsActivity::class.java)
            startActivity(intent)
        }
        
        binding.btnAddPhotos.setOnClickListener {
            if (selectedPhotoUris.size < 5) {
                photoPickerLauncher.launch("image/*")
            } else {
                Toast.makeText(this, "Maximum 5 photos allowed", Toast.LENGTH_SHORT).show()
            }
        }
        
        binding.btnRaiseTicket.setOnClickListener {
            validateAndSubmitTicket()
        }
    }
    
    private fun observeViewModel() {
        viewModel.ticketSubmissionState.observe(this) { state ->
            when (state) {
                is TicketSubmissionState.Idle -> {
                    hideLoading()
                }
                is TicketSubmissionState.Loading -> {
                    showLoading()
                }
                is TicketSubmissionState.Success -> {
                    hideLoading()
                    DialogUtils.showStatusDialog(
                        this,
                        true,
                        "Success!",
                        "Your ticket has been raised successfully."
                    ) {
                        val intent = android.content.Intent(this, MyTicketsActivity::class.java)
                        startActivity(intent)
                        finish()
                    }
                    clearForm()
                    viewModel.resetState()
                }
                is TicketSubmissionState.Error -> {
                    hideLoading()
                    DialogUtils.showStatusDialog(
                        this,
                        false,
                        "Error!",
                        state.message
                    )
                    viewModel.resetState()
                }
            }
        }
        
        viewModel.photoUploadProgress.observe(this) { progress ->
            // You can show progress here if needed
        }
    }
    
    private fun updatePhotosView() {
        if (selectedPhotoUris.isEmpty()) {
            binding.rvPhotos.visibility = View.GONE
        } else {
            binding.rvPhotos.visibility = View.VISIBLE
            photosAdapter.notifyDataSetChanged()
        }
    }
    
    private fun validateAndSubmitTicket() {
        val category = binding.actvCategory.text.toString().trim()
        val subject = binding.etSubject.text.toString().trim()
        val description = binding.etDescription.text.toString().trim()
        
        // Validation
        if (category.isEmpty()) {
            Toast.makeText(this, "Please select a category", Toast.LENGTH_SHORT).show()
            return
        }
        
        if (subject.isEmpty()) {
            binding.tilSubject.error = "Subject is required"
            return
        }
        
        if (description.isEmpty()) {
            binding.tilDescription.error = "Description is required"
            return
        }
        
        if (description.length < 10) {
            binding.tilDescription.error = "Please provide more details (minimum 10 characters)"
            return
        }
        
        // Clear errors
        binding.tilSubject.error = null
        binding.tilDescription.error = null
        
        // Submit via ViewModel
        viewModel.submitTicket(category, subject, description, selectedPhotoUris)
    }
    
    private fun showLoading() {
        DialogUtils.showLoadingDialog(this, "Submitting ticket...")
        binding.btnRaiseTicket.isEnabled = false
    }
    
    private fun hideLoading() {
        DialogUtils.hideLoadingDialog()
        binding.btnRaiseTicket.isEnabled = true
        binding.btnRaiseTicket.text = "Raise a Ticket"
    }
    
    private fun clearForm() {
        binding.actvCategory.text.clear()
        binding.etSubject.text?.clear()
        binding.etDescription.text?.clear()
        selectedPhotoUris.clear()
        updatePhotosView()
    }
}
