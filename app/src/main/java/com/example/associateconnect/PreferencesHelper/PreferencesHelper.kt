package com.example.associateconnect.PreferencesHelper



import android.content.Context
import android.content.SharedPreferences
import com.example.associateconnect.DataClass.AdvisorDataClass
import com.google.gson.Gson

class PreferencesHelper(context: Context) {
    private val sharedPref: SharedPreferences = context.getSharedPreferences("advisor_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()

    fun saveAdvisorData(advisorData: AdvisorDataClass) {
        val json = gson.toJson(advisorData)
        sharedPref.edit().putString("advisor_data", json).apply()
    }

    fun getAdvisorData(): AdvisorDataClass? {
        val json = sharedPref.getString("advisor_data", null)
        return if (json != null) {
            gson.fromJson(json, AdvisorDataClass::class.java)
        } else {
            null
        }
    }

    fun clearAdvisorData() {
        sharedPref.edit().remove("advisor_data").apply()
    }

    fun setOnboardingComplete(complete: Boolean) {
        sharedPref.edit().putBoolean("onboarding_complete", complete).apply()
    }

    fun isOnboardingComplete(): Boolean {
        return sharedPref.getBoolean("onboarding_complete", false)
    }

    fun setCurrentStep(step: Int) {
        sharedPref.edit().putInt("current_step", step).apply()
    }

    fun getCurrentStep(): Int {
        return sharedPref.getInt("current_step", 1)
    }
}