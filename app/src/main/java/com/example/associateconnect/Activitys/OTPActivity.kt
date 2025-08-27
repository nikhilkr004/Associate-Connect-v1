package com.example.associateconnect.Activitys

import android.content.ContentValues.TAG
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.associateconnect.DialogUtils
import com.example.associateconnect.MainActivity
import com.example.associateconnect.R
import com.example.associateconnect.databinding.ActivityOtpactivityBinding
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import java.util.concurrent.TimeUnit

class OTPActivity : AppCompatActivity() {
    private val binding by lazy {
        ActivityOtpactivityBinding.inflate(layoutInflater)
    }

    private lateinit var auth: FirebaseAuth
    private lateinit var verificationId: String
    private lateinit var resendToken: PhoneAuthProvider.ForceResendingToken
    private lateinit var phoneNumber: String

    private val otpFields = mutableListOf<EditText>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        auth = FirebaseAuth.getInstance()

        // Get verification ID and phone number from intent
        verificationId = intent.getStringExtra("verificationId") ?: ""
        phoneNumber = intent.getStringExtra("phoneNumber") ?: ""
        resendToken = intent.getParcelableExtra("resendToken")!!

        // Display phone number
        binding.enteredMobileNumber.text = "Verify $phoneNumber"

        // Initialize OTP fields
        otpFields.apply {
            add(binding.otp1)
            add(binding.otp2)
            add(binding.otp3)
            add(binding.otp4)
            add(binding.otp5)
            add(binding.otp6)
        }

        setupOtpFields()

        binding.resendOtpBtn.setOnClickListener {
            DialogUtils.showLoadingDialog(this, "Resending OTP")
            resendVerificationCode()
        }

        binding.verifyOtpBtn.setOnClickListener {
            verifyOtp()
        }
    }

    private fun resendVerificationCode() {
        try {
            val options = PhoneAuthOptions.newBuilder(auth)
                .setPhoneNumber("+91$phoneNumber")
                .setTimeout(60L, TimeUnit.SECONDS)
                .setActivity(this)
                .setCallbacks(callbacks)
                .setForceResendingToken(resendToken)
                .build()

            PhoneAuthProvider.verifyPhoneNumber(options)
        } catch (e: IllegalArgumentException) {
            DialogUtils.hideLoadingDialog()
            Toast.makeText(this, "Error starting verification: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
        override fun onVerificationCompleted(credential: PhoneAuthCredential) {
            signInWithPhoneAuthCredential(credential)
        }

        override fun onVerificationFailed(e: FirebaseException) {
            Log.w(TAG, "Verification failed", e)
            runOnUiThread {
                DialogUtils.showStatusDialog(
                    this@OTPActivity,
                    false,
                    title = "Failure",
                    message = "Verification failed"
                )

                val errorMessage = when {
                    e is FirebaseAuthInvalidCredentialsException -> "Invalid phone number format"
                    e.message?.contains("RECAPTCHA") == true -> "Verification failed. Please try again"
                    else -> "Error: ${e.localizedMessage}"
                }
                Toast.makeText(this@OTPActivity, errorMessage, Toast.LENGTH_LONG).show()
            }
        }

        override fun onCodeSent(
            verificationId: String,
            token: PhoneAuthProvider.ForceResendingToken
        ) {
            this@OTPActivity.verificationId = verificationId
            this@OTPActivity.resendToken = token

            DialogUtils.showStatusDialog(
                this@OTPActivity,
                true,
                title = "SUCCESS",
                message = "OTP has been successfully sent"
            )
        }
    }

    private fun setupOtpFields() {
        for (i in 0 until otpFields.size) {
            otpFields[i].addTextChangedListener(OtpTextWatcher(i))
            otpFields[i].setOnKeyListener(OtpKeyListener(i))

            if (i == otpFields.size - 1) {
                otpFields[i].imeOptions = EditorInfo.IME_ACTION_DONE
                otpFields[i].setOnEditorActionListener { _, actionId, _ ->
                    if (actionId == EditorInfo.IME_ACTION_DONE) {
                        verifyOtp()
                        DialogUtils.showLoadingDialog(this@OTPActivity, "Verifying OTP")
                        true
                    } else {
                        DialogUtils.hideLoadingDialog()
                        false
                    }
                }
            }
        }
    }

    private fun verifyOtp() {
        val otp = otpFields.joinToString("") { it.text.toString() }

        if (otp.length == 6) {
            val credential = PhoneAuthProvider.getCredential(verificationId, otp)
            signInWithPhoneAuthCredential(credential)
        } else {
            DialogUtils.showStatusDialog(
                this@OTPActivity,
                false,
                title = "Failure",
                message = "Enter Valid OTP"
            )
            Toast.makeText(this, "Please enter complete OTP", Toast.LENGTH_SHORT).show()
        }
    }

    private fun signInWithPhoneAuthCredential(credential: PhoneAuthCredential) {
        auth.signInWithCredential(credential)
            .addOnCompleteListener(this) { task ->
                DialogUtils.hideLoadingDialog()
                if (task.isSuccessful) {
                    checkUserExists { exists ->
                        if (exists) {
                            DialogUtils.showStatusDialog(
                                this@OTPActivity,
                                true,
                                "Success",
                                "Login successful"
                            ) {
                                navigateToMainActivity()
                            }
                        } else {
                            DialogUtils.showStatusDialog(
                                this@OTPActivity,
                                true,
                                "Welcome",
                                "Please complete your profile"
                            ) {
                                navigateToPersonalScreen()
                            }
                        }
                    }
                } else {
                    DialogUtils.showStatusDialog(
                        this@OTPActivity,
                        false,
                        "Error",
                        "Invalid OTP"
                    )
                    otpFields.forEach { it.text.clear() }
                    otpFields[0].requestFocus()
                }
            }
    }

    inner class OtpTextWatcher(private val currentIndex: Int) : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

        override fun afterTextChanged(s: Editable?) {
            if (s?.length == 1) {
                if (currentIndex < otpFields.size - 1) {
                    otpFields[currentIndex + 1].requestFocus()
                } else {
                    verifyOtp()
                }
            } else if (s?.isEmpty() == true && currentIndex > 0) {
                otpFields[currentIndex - 1].requestFocus()
            }
        }
    }

    inner class OtpKeyListener(private val currentIndex: Int) : View.OnKeyListener {
        override fun onKey(v: View?, keyCode: Int, event: KeyEvent?): Boolean {
            if (keyCode == KeyEvent.KEYCODE_DEL && event?.action == KeyEvent.ACTION_DOWN) {
                if (otpFields[currentIndex].text.isEmpty() && currentIndex > 0) {
                    otpFields[currentIndex - 1].requestFocus()
                    return true
                }
            }
            return false
        }
    }

    private fun checkUserExists(callback: (Boolean) -> Unit) {
        val currentUser = auth.currentUser
        if (currentUser != null) {
            FirebaseFirestore.getInstance().collection("users")
                .document(currentUser.uid)
                .get()
                .addOnSuccessListener { document ->
                    callback(document.exists())
                }
                .addOnFailureListener {
                    callback(false)
                }
        } else {
            callback(false)
        }
    }

    private fun navigateToMainActivity() {
        startActivity(Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        })
        finish()
    }

    private fun navigateToPersonalScreen() {
        startActivity(Intent(this, AdvisorInformationActivity::class.java).apply {
            putExtra("user_number", phoneNumber)
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP
        })
        finish()
    }
}