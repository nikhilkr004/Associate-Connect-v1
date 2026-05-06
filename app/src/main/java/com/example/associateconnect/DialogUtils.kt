package com.example.associateconnect

import android.app.AlertDialog
import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.ViewGroup
import android.view.Window
import android.widget.Button
import android.widget.TextView
import com.airbnb.lottie.LottieAnimationView

import kotlin.apply

object DialogUtils {

    fun showStatusDialog(
        context: Context,
        isSuccess: Boolean,
        title: String,
        message: String,
        action: (() -> Unit)? = null
    ): Dialog {
        val dialog = Dialog(context)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setCancelable(false)
        dialog.setContentView(R.layout.loding_dialog)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val animationView = dialog.findViewById<LottieAnimationView>(R.id.lottieAnimation)
        val tvTitle = dialog.findViewById<TextView>(R.id.tvDialogTitle)
        val tvMessage = dialog.findViewById<TextView>(R.id.tvDialogMessage)
        val btnAction = dialog.findViewById<TextView>(R.id.btnDialogAction)

        if (isSuccess) {
            animationView.setAnimation(R.raw.success_animation)
            tvTitle.setTextColor(context.getColor(R.color.green))
        } else {
            animationView.setAnimation(R.raw.error_animation)
            tvTitle.setTextColor(context.getColor(R.color.red))
        }

        tvTitle.text = title
        tvMessage.text = message

        btnAction.setOnClickListener {
            dialog.dismiss()
            action?.invoke()
        }

        dialog.show()
        return dialog
    }




    private var loadingDialog: Dialog? = null

    fun showLoadingDialog(context: Context, message: String = "") {
        // If it's showing with the SAME context, just update text (optional) or return
        if (loadingDialog?.isShowing == true && loadingDialog?.context == context) {
            return
        }

        // If it's showing with a DIFFERENT context (or we want to be safe), dismiss it first
        hideLoadingDialog()

        try {
            loadingDialog = Dialog(context)
            loadingDialog?.apply {
                requestWindowFeature(Window.FEATURE_NO_TITLE)
                setContentView(R.layout.progress_bar_dialog)
                setCancelable(false)
                
                // Set background to transparent
                window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    
                findViewById<TextView>(R.id.loadingText)?.text = message
    
                show()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }


    fun hideLoadingDialog() {
        try {
            if (loadingDialog?.isShowing == true) {
                loadingDialog?.dismiss()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            loadingDialog = null
        }
    }


    val ADVISOR_ALL_SPECIALIZATIONS = listOf(
        "Tax Planning",
        "Retirement",
        "Investments",
        "Insurance",
        "Estate Planning",
            "Debt Management",
        "Crypto",
        "Stock Market",
        "Mutual Funds",
        "Real Estate"
        // Add more as needed
    )
    fun showCertificationSelectionDialog(
        context: Context,
        certifications: List<String>,
        onCertificationSelected: (String) -> Unit
    ) {
        val dialog = AlertDialog.Builder(context)
            .setTitle("Select Certification Type")
            .setItems(certifications.toTypedArray()) { _, which ->
                onCertificationSelected(certifications[which])
            }
            .setNegativeButton("Cancel") { dialog, _ ->
                dialog.dismiss()
            }
            .create()

        dialog.show()
    }

    fun showEndSessionDialog(context: Context, onConfirm: () -> Unit) {
        val dialog = Dialog(context)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_end_session)
        dialog.setCancelable(true)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val btnCancel = dialog.findViewById<Button>(R.id.btnCancel)
        val btnEnd = dialog.findViewById<Button>(R.id.btnEndSession)

        btnCancel.setOnClickListener {
            dialog.dismiss()
        }

        btnEnd.setOnClickListener {
            dialog.dismiss()
            onConfirm()
        }

        dialog.show()
    }

    fun showEarningsWaitDialog(context: Context, earnings: Double): Dialog {
        val dialog = Dialog(context)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.progress_bar_dialog) // Reusing progress layout but we might want custom
        dialog.setCancelable(false)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val tvMessage = dialog.findViewById<TextView>(R.id.loadingText)
        tvMessage?.text = "Session Ended.\nTotal Earnings: ₹${String.format("%.2f", earnings)}\n\nProcessing Payment..."

        dialog.show()
        return dialog
    }
}