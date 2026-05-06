package com.example.associateconnect.PreferencesHelper



import android.content.Context
import android.content.SharedPreferences
import com.example.associateconnect.data.model.AdvisorDataClass
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonDeserializationContext
import com.google.gson.JsonDeserializer
import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive
import com.google.gson.JsonSerializationContext
import com.google.gson.JsonSerializer
import com.google.firebase.Timestamp
import java.util.Date
import java.lang.reflect.Type

class PreferencesHelper(context: Context) {
    private val sharedPref: SharedPreferences = context.getSharedPreferences("advisor_prefs", Context.MODE_PRIVATE)
    
    // Register TypeAdapter for Firebase Timestamp
    private val gson: Gson = GsonBuilder()
        .registerTypeAdapter(Timestamp::class.java, object : JsonSerializer<Timestamp>, JsonDeserializer<Timestamp> {
            override fun serialize(src: Timestamp?, typeOfSrc: Type?, context: JsonSerializationContext?): JsonElement {
                return JsonPrimitive(src?.toDate()?.time ?: 0L)
            }

            override fun deserialize(json: JsonElement?, typeOfT: Type?, context: JsonDeserializationContext?): Timestamp {
                return try {
                    val time = json?.asLong ?: 0L
                    Timestamp(Date(time))
                } catch (e: Exception) {
                    Timestamp.now()
                }
            }
        })
        .create()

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

    fun saveUserRole(isAdvisor: Boolean) {
        sharedPref.edit().putBoolean("is_advisor", isAdvisor).apply()
    }

    fun isAdvisor(): Boolean {
        // Default false or true? If default is false (User), then Advisor won't be blocked until set.
        // If default is true (Advisor), then User won't receive calls until set.
        // Safest: Default false? If I am Advisor, I log in, MainActivity sets it to true.
        return sharedPref.getBoolean("is_advisor", false)
    }
}