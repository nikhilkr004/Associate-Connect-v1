package com.example.associateconnect.ui.activity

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
import androidx.core.content.ContextCompat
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
    private lateinit var db: FirebaseFirestore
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
        db = FirebaseFirestore.getInstance()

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
            DialogUtils.showLoadingDialog(this, "Resending OTP...")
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
            Log.d(TAG, "Verification completed automatically")
            DialogUtils.showLoadingDialog(this@OTPActivity, "Verifying...")
            signInWithPhoneAuthCredential(credential)
        }

        override fun onVerificationFailed(e: FirebaseException) {
            Log.w(TAG, "Verification failed", e)
            runOnUiThread {
                DialogUtils.hideLoadingDialog()

                val errorMessage = when {
                    e is FirebaseAuthInvalidCredentialsException -> "Invalid phone number format"
                    e.message?.contains("RECAPTCHA") == true -> "Verification failed. Please try again"
                    e.message?.contains("quota") == true -> "SMS quota exceeded. Please try again later"
                    else -> "Verification failed: ${e.localizedMessage}"
                }

                DialogUtils.showStatusDialog(
                    this@OTPActivity,
                    false,
                    title = "Verification Failed",
                    message = errorMessage
                )
            }
        }

        override fun onCodeSent(
            verificationId: String,
            token: PhoneAuthProvider.ForceResendingToken
        ) {
            Log.d(TAG, "OTP code sent successfully")
            this@OTPActivity.verificationId = verificationId
            this@OTPActivity.resendToken = token

            DialogUtils.hideLoadingDialog()
            DialogUtils.showStatusDialog(
                this@OTPActivity,
                true,
                title = "OTP Sent",
                message = "OTP has been successfully sent to $phoneNumber"
            ) {
                // Auto-focus first OTP field after OTP sent
                otpFields[0].requestFocus()
            }
        }

        override fun onCodeAutoRetrievalTimeOut(verificationId: String) {
            Log.d(TAG, "OTP auto retrieval timeout")
            runOnUiThread {
                DialogUtils.hideLoadingDialog()
                Toast.makeText(this@OTPActivity, "OTP timeout. Please request again.", Toast.LENGTH_SHORT).show()
            }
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
                        true
                    } else {
                        false
                    }
                }
            }
        }
    }

    private fun verifyOtp() {
        val otp = otpFields.joinToString("") { it.text.toString() }

        if (otp.length == 6) {
            DialogUtils.showLoadingDialog(this, "Verifying OTP...")
            val credential = PhoneAuthProvider.getCredential(verificationId, otp)
            signInWithPhoneAuthCredential(credential)
        } else {
            DialogUtils.showStatusDialog(
                this,
                false,
                title = "Incomplete OTP",
                message = "Please enter all 6 digits"
            )
            highlightEmptyOtpFields()
        }
    }

    private fun highlightEmptyOtpFields() {
        for (i in 0 until otpFields.size) {
            if (otpFields[i].text.isEmpty()) {
                otpFields[i].background = ContextCompat.getDrawable(this, R.drawable.otp_field_error_bg)
                otpFields[i].requestFocus()
            } else {
                otpFields[i].background = ContextCompat.getDrawable(this, R.drawable.otp_field_bg)
            }
        }
    }

    private fun signInWithPhoneAuthCredential(credential: PhoneAuthCredential) {
        auth.signInWithCredential(credential)
            .addOnCompleteListener(this) { task ->
                if (task.isSuccessful) {
                    Log.d(TAG, "Phone authentication successful")
                    checkUserExistsAndRedirect()
                } else {
                    DialogUtils.hideLoadingDialog()
                    Log.w(TAG, "Sign-in failed", task.exception)

                    val errorMessage = when (task.exception) {
                        is FirebaseAuthInvalidCredentialsException -> "Invalid OTP. Please try again."
                        else -> "Authentication failed: ${task.exception?.message}"
                    }

                    DialogUtils.showStatusDialog(
                        this,
                        false,
                        title = "Authentication Failed",
                        message = errorMessage
                    ) {
                        // Clear OTP fields and focus on first field
                        otpFields.forEach { it.text.clear() }
                        otpFields[0].requestFocus()
                    }
                }
            }
    }

    private fun checkUserExistsAndRedirect() {
        val currentUser = auth.currentUser
        if (currentUser != null) {
            // Check in both 'users' and 'advisors' collections
            checkUserInCollections(currentUser.uid) { userExists, advisorExists ->
                DialogUtils.hideLoadingDialog()

                when {
                    advisorExists -> {
                        // User is an advisor - redirect to MainActivity
                        Log.d(TAG, "User exists as advisor, redirecting to MainActivity")
                        DialogUtils.showStatusDialog(
                            this,
                            true,
                            "Login Successful",
                            "Welcome back!"
                        ) {
                            navigateToMainActivity()
                        }
                    }
                    userExists -> {
                        // User exists but not as advisor - redirect to AdvisorInformationActivity
                        Log.d(TAG, "User exists but not as advisor, redirecting to profile setup")
                        DialogUtils.showStatusDialog(
                            this,
                            true,
                            "Welcome Back",
                            "Please complete your advisor profile"
                        ) {
                            navigateToAdvisorInformationActivity()
                        }
                    }
                    else -> {
                        // New user - redirect to AdvisorInformationActivity
                        Log.d(TAG, "New user, redirecting to profile setup")
                        DialogUtils.showStatusDialog(
                            this,
                            true,
                            "Welcome",
                            "Please complete your profile to continue"
                        ) {
                            navigateToAdvisorInformationActivity()
                        }
                    }
                }
            }
        } else {
            DialogUtils.hideLoadingDialog()
            DialogUtils.showStatusDialog(
                this,
                false,
                "Error",
                "User authentication failed. Please try again."
            )
        }
    }

    private fun checkUserInCollections(userId: String, callback: (Boolean, Boolean) -> Unit) {
        // Check if user exists in 'advisors' collection (already setup as advisor)
        db.collection("advisors")
            .document(userId)
            .get()
            .addOnSuccessListener { advisorDocument ->
                if (advisorDocument.exists()) {
                    // User exists as advisor
                    callback(true, true)
                } else {
                    // Check if user exists in 'users' collection (basic user account)
                    db.collection("users")
                        .document(userId)
                        .get()
                        .addOnSuccessListener { userDocument ->
                            callback(userDocument.exists(), false)
                        }
                        .addOnFailureListener {
                            // If failed to check users collection, assume new user
                            callback(false, false)
                        }
                }
            }
            .addOnFailureListener {
                // If failed to check advisors collection, check users collection
                db.collection("users")
                    .document(userId)
                    .get()
                    .addOnSuccessListener { userDocument ->
                        callback(userDocument.exists(), false)
                    }
                    .addOnFailureListener {
                        // If both checks fail, assume new user
                        callback(false, false)
                    }
            }
    }

    inner class OtpTextWatcher(private val currentIndex: Int) : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

        override fun afterTextChanged(s: Editable?) {
            // Reset background when user types
            otpFields[currentIndex].background = ContextCompat.getDrawable(this@OTPActivity, R.drawable.otp_field_bg)

            if (s?.length == 1) {
                if (currentIndex < otpFields.size - 1) {
                    otpFields[currentIndex + 1].requestFocus()
                } else {
                    // Auto verify when last digit is entered
                    verifyOtp()
                }
            } else if (s?.isEmpty() == true && currentIndex > 0) {
                otpFields[currentIndex - 1].requestFocus()
            }

            // Enable/disable verify button based on OTP completion
            val otpComplete = otpFields.all { it.text.length == 1 }
            binding.verifyOtpBtn.isEnabled = otpComplete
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

    private fun navigateToMainActivity() {
        startActivity(Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        })
        finish()
    }

    private fun navigateToAdvisorInformationActivity() {
        startActivity(Intent(this, AdvisorInformationActivity::class.java).apply {
            putExtra("phoneNumber", phoneNumber)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        })
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        DialogUtils.hideLoadingDialog()
    }
}