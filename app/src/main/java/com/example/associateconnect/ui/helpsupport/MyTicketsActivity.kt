package com.example.associateconnect.ui.helpsupport

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.associateconnect.DialogUtils
import com.example.associateconnect.databinding.ActivityMyTicketsBinding
import com.example.associateconnect.data.repository.SupportRepository
import com.example.associateconnect.ui.adapters.TicketAdapter
import kotlinx.coroutines.launch

class MyTicketsActivity : AppCompatActivity() {
    
    private val binding by lazy {
        ActivityMyTicketsBinding.inflate(layoutInflater)
    }
    
    private val repository = SupportRepository()
    private lateinit var adapter: TicketAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(binding.root)
        
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        setupUI()
        loadTickets()
    }

    private fun setupUI() {
        val toolbarBinding = com.example.associateconnect.databinding.LayoutToolbarBinding.bind(binding.toolbar.root)
        toolbarBinding.btnBack.setOnClickListener {
            finish()
        }

        adapter = TicketAdapter(emptyList()) { ticket ->
            // TODO: Open ticket details if needed
            Toast.makeText(this, "Ticket ID: ${ticket.ticketId}", Toast.LENGTH_SHORT).show()
        }
        
        binding.rvTickets.layoutManager = LinearLayoutManager(this)
        binding.rvTickets.adapter = adapter
    }

    private fun loadTickets() {
        binding.progressBar.visibility = View.VISIBLE
        binding.tvEmptyState.visibility = View.GONE
        
        lifecycleScope.launch {
            try {
                val tickets = repository.getUserTickets()
                
                binding.progressBar.visibility = View.GONE
                
                if (tickets.isEmpty()) {
                    binding.tvEmptyState.visibility = View.VISIBLE
                } else {
                    binding.rvTickets.visibility = View.VISIBLE
                    adapter.updateList(tickets)
                }
            } catch (e: Exception) {
                binding.progressBar.visibility = View.GONE
            } catch (e: Exception) {
                binding.progressBar.visibility = View.GONE
                DialogUtils.showStatusDialog(
                    this@MyTicketsActivity,
                    false,
                    "Error Loading Tickets",
                    e.message ?: "Unknown error occurred"
                )
            }
            }
        }
    }

