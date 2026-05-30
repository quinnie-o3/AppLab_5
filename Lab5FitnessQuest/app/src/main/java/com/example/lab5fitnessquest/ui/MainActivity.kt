package com.example.lab5fitnessquest.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.animation.AnimationUtils
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.lab5fitnessquest.R
import com.example.lab5fitnessquest.async.CaloriesAsyncTask
import com.example.lab5fitnessquest.data.AppDatabase
import com.example.lab5fitnessquest.data.StepRepository
import com.example.lab5fitnessquest.databinding.ActivityMainBinding
import com.example.lab5fitnessquest.gemini.GeminiSuggestionRepository
import com.example.lab5fitnessquest.service.StepBackgroundService
import com.example.lab5fitnessquest.wear.WearSyncHelper
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private val geminiRepo = GeminiSuggestionRepository()
    private lateinit var repository: StepRepository
    private val badgeAdapter = BadgeAdapter()

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            Toast.makeText(this, "Notification permission granted", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val database = AppDatabase.getDatabase(this, lifecycleScope)
        repository = StepRepository(database.stepDao(), database.achievementDao())

        checkPermissions()
        setupUI()
        observeData()
    }

    private fun checkPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun setupUI() {
        setSupportActionBar(binding.toolbar)
        binding.rvBadges.adapter = badgeAdapter

        binding.btnServiceDemo.setOnClickListener {
            startActivity(Intent(this, ServiceDemoActivity::class.java))
        }

        binding.btnAlarms.setOnClickListener {
            startActivity(Intent(this, AlarmListActivity::class.java))
        }

        binding.btnStartSimulation.setOnClickListener {
            startService(Intent(this, StepBackgroundService::class.java))
            Toast.makeText(this, "Simulation started", Toast.LENGTH_SHORT).show()
        }

        binding.btnAsyncTaskDemo.setOnClickListener {
            val steps = binding.tvSteps.text.toString().toIntOrNull() ?: 0
            CaloriesAsyncTask { result ->
                binding.tvCalories.text = String.format("%.1f kcal", result.calories)
                binding.tvPoints.text = "${result.points} pts"
                Toast.makeText(this, "AsyncTask: Calc complete!", Toast.LENGTH_SHORT).show()
            }.execute(steps)
        }

        binding.btnAskGemini.setOnClickListener {
            val steps = binding.tvSteps.text.toString().toIntOrNull() ?: 0
            binding.tvGeminiSuggestion.text = "Asking Gemini Coach..."
            lifecycleScope.launch {
                val suggestion = geminiRepo.getWorkoutSuggestion(steps)
                binding.tvGeminiSuggestion.text = suggestion
            }
        }
    }

    private fun observeData() {
        lifecycleScope.launch {
            repository.getTotalStepsToday().collect { steps ->
                val totalSteps = steps ?: 0
                val prevSteps = binding.tvSteps.text.toString().toIntOrNull() ?: 0
                
                binding.tvSteps.text = totalSteps.toString()
                binding.progressBarSteps.progress = totalSteps
                binding.progressBarSteps.max = 10000
                
                if (totalSteps > prevSteps) {
                    val anim = AnimationUtils.loadAnimation(this@MainActivity, android.R.anim.fade_in)
                    binding.tvSteps.startAnimation(anim)
                }

                binding.tvCalories.text = String.format("%.1f kcal", totalSteps * 0.04)
                binding.tvPoints.text = "${totalSteps / 100} pts"
                
                // Mock WearOS Sync
                WearSyncHelper.syncStepsToWear(totalSteps, totalSteps * 0.04, totalSteps / 100)

                // Check achievements
                val unlocked = repository.checkAchievements(totalSteps)
                if (unlocked.isNotEmpty()) {
                    unlocked.forEach {
                        Toast.makeText(this@MainActivity, "Achievement Unlocked: ${it.name}!", Toast.LENGTH_LONG).show()
                        WearSyncHelper.syncAchievementsToWear(it.name)
                    }
                }
            }
        }

        lifecycleScope.launch {
            repository.getAllAchievements().collect { badges ->
                badgeAdapter.submitList(badges)
            }
        }
    }
}
