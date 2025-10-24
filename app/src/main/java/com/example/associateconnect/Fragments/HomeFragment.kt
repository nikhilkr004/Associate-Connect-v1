package com.example.associateconnect.Fragments

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.example.associateconnect.databinding.FragmentHomeBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        checkIfAdvisor()
        setupClickListeners()
    }

    private fun checkIfAdvisor() {
        val currentUser = auth.currentUser
        if (currentUser != null) {
            // Check if user exists in advisors collection
            db.collection("advisors").document(currentUser.uid)
                .get()
                .addOnSuccessListener { document ->
                    if (document.exists()) {
                        // User is already an advisor
                        loadAdvisorProfile()
                        binding.btnGoOnline.isEnabled = false
                        binding.btnGoOffline.isEnabled = true
                        binding.tvStatus.text = "Status: Online ✅"
                    } else {
                        // User is not an advisor, show become advisor option
                        showBecomeAdvisorOption()
                    }
                }
        }
    }

    private fun showBecomeAdvisorOption() {
        binding.tvAdvisorInfo.text = "You are not registered as an advisor"
        binding.btnGoOnline.text = "Become Advisor"
        binding.btnGoOnline.isEnabled = true
        binding.btnGoOffline.isEnabled = false
        binding.tvStatus.text = "Status: Not Registered"
    }

    private fun loadAdvisorProfile() {
        val currentUser = auth.currentUser
        if (currentUser != null) {
            // Load from advisors collection
            db.collection("advisors").document(currentUser.uid)
                .get()
                .addOnSuccessListener { document ->
                    if (document.exists()) {
                        val name = document.getString("name") ?: "Advisor"
                        val specialization = document.getString("specialization") ?: "General"
                        val rating = document.getDouble("rating") ?: 4.5

                        binding.tvAdvisorInfo.text = "Welcome, $name!\nSpecialization: $specialization\nRating: $rating"

                        // Start listening for calls only if advisor is registered
                        listenForIncomingCalls()
                    }
                }
        }
    }

    private fun setupClickListeners() {
        binding.btnGoOnline.setOnClickListener {
            becomeAdvisorOrGoOnline()
        }

        binding.btnGoOffline.setOnClickListener {
            goOffline()
        }
    }

    private fun becomeAdvisorOrGoOnline() {
        val currentUser = auth.currentUser
        if (currentUser != null) {
            // First check if user exists in users collection
            db.collection("users").document(currentUser.uid)
                .get()
                .addOnSuccessListener { userDocument ->
                    if (userDocument.exists()) {
                        val userName = userDocument.getString("name") ?: "Advisor"
                        val userEmail = userDocument.getString("email") ?: ""

                        // Register as advisor
                        db.collection("advisors").document(currentUser.uid)
                            .set(mapOf(
                                "advisorId" to currentUser.uid,
                                "name" to userName,
                                "email" to userEmail,
                                "specialization" to "General Advisor",
                                "rating" to 4.5,
                                "status" to "online",
                                "pricePerMinute" to 10.0,
                                "createdAt" to System.currentTimeMillis(),
                                "lastOnline" to System.currentTimeMillis()
                            ))
                            .addOnSuccessListener {
                                binding.tvStatus.text = "Status: Online ✅"
                                binding.btnGoOnline.isEnabled = false
                                binding.btnGoOffline.isEnabled = true
                                binding.btnGoOnline.text = "Go Online"
                                Toast.makeText(requireContext(), "You are now registered as Advisor", Toast.LENGTH_SHORT).show()

                                // Update user type in users collection
                                db.collection("users").document(currentUser.uid)
                                    .update("userType", "advisor")

                                loadAdvisorProfile()
                            }
                            .addOnFailureListener { e ->
                                Toast.makeText(requireContext(), "Error becoming advisor: ${e.message}", Toast.LENGTH_SHORT).show()
                            }
                    }
                }
        }
    }

    private fun goOffline() {
        val currentUser = auth.currentUser
        if (currentUser != null) {
            db.collection("advisors").document(currentUser.uid)
                .update("status", "offline")
                .addOnSuccessListener {
                    binding.tvStatus.text = "Status: Offline ❌"
                    binding.btnGoOnline.isEnabled = true
                    binding.btnGoOffline.isEnabled = false
                    Toast.makeText(requireContext(), "You are now offline", Toast.LENGTH_SHORT).show()
                }
                .addOnFailureListener { e ->
                    Toast.makeText(requireContext(), "Error going offline: ${e.message}", Toast.LENGTH_SHORT).show()
                }
        }
    }

    // ✅ INCOMING CALLS DETECT KAREGA
    private fun listenForIncomingCalls() {
        val currentUser = auth.currentUser
        if (currentUser != null) {
            db.collection("calls")
                .whereEqualTo("advisorId", currentUser.uid)
                .whereEqualTo("status", "ringing")
                .addSnapshotListener { snapshots, error ->
                    if (error != null) {
                        Log.e("AdvisorHome", "Listen failed: $error")
                        return@addSnapshotListener
                    }

                    snapshots?.documents?.forEach { document ->
                        val callId = document.id
                        val callerId = document.getString("callerId") ?: ""
                        val channelName = document.getString("channelName") ?: ""

                        Log.d("AdvisorHome", "Incoming call detected: $callId from $callerId")



                        // Update call status to avoid multiple notifications
                        document.reference.update("status", "notified")
                            .addOnFailureListener { e ->
                                Log.e("AdvisorHome", "Error updating call status: ${e.message}")
                            }
                    }
                }
        }
    }



    override fun onResume() {
        super.onResume()
        // Refresh status when fragment resumes
        checkIfAdvisor()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        fun newInstance() = HomeFragment()
    }
}