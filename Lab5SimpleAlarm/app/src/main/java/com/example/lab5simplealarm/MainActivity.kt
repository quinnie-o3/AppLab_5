package com.example.lab5simplealarm

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.lab5simplealarm.alarm.AlarmScheduler
import com.example.lab5simplealarm.data.AlarmDatabase
import com.example.lab5simplealarm.data.AlarmEntity
import com.example.lab5simplealarm.data.AlarmRepository
import com.example.lab5simplealarm.databinding.ActivityMainBinding
import com.example.lab5simplealarm.ui.AddEditAlarmActivity
import com.example.lab5simplealarm.ui.AlarmAdapter
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var repository: AlarmRepository
    private lateinit var adapter: AlarmAdapter

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (!isGranted) {
            Toast.makeText(this, "Notification permission is required to show alarm alerts", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Set Toolbar
        setSupportActionBar(binding.toolbar)

        val database = AlarmDatabase.getDatabase(this)
        repository = AlarmRepository(database.alarmDao())

        setupRecyclerView()
        checkPermissions()

        binding.fabAddAlarm.setOnClickListener {
            val intent = Intent(this, AddEditAlarmActivity::class.java)
            startActivity(intent)
        }

        observeAlarms()
    }

    private fun setupRecyclerView() {
        adapter = AlarmAdapter(
            onItemClick = { alarm ->
                val intent = Intent(this, AddEditAlarmActivity::class.java).apply {
                    putExtra("ALARM_ID", alarm.id)
                }
                startActivity(intent)
            },
            onToggleClick = { alarm, isChecked ->
                toggleAlarm(alarm, isChecked)
            }
        )
        binding.rvAlarms.layoutManager = LinearLayoutManager(this)
        binding.rvAlarms.adapter = adapter
    }

    private fun observeAlarms() {
        lifecycleScope.launch {
            repository.allAlarms.collect { alarms ->
                adapter.submitList(alarms)
                binding.emptyState.visibility = if (alarms.isEmpty()) View.VISIBLE else View.GONE
            }
        }
    }

    private fun toggleAlarm(alarm: AlarmEntity, enabled: Boolean) {
        if (alarm.enabled == enabled) return
        
        val updatedAlarm = alarm.copy(enabled = enabled)
        lifecycleScope.launch {
            repository.update(updatedAlarm)
            if (enabled) {
                AlarmScheduler.scheduleAlarm(this@MainActivity, updatedAlarm)
                Toast.makeText(this@MainActivity, "Alarm enabled", Toast.LENGTH_SHORT).show()
            } else {
                AlarmScheduler.cancelAlarm(this@MainActivity, updatedAlarm)
                Toast.makeText(this@MainActivity, "Alarm disabled", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun checkPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
