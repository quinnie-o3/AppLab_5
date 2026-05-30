package com.example.lab5recapservices

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.AsyncTask
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.lifecycleScope
import com.example.lab5recapservices.service.MyBackgroundService
import com.example.lab5recapservices.service.MyBoundService
import com.example.lab5recapservices.service.MyForegroundService
import com.example.lab5recapservices.ui.theme.Lab5RecapServicesTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private var myBoundService: MyBoundService? = null
    private var isBound by mutableStateOf(false)
    
    private var asyncTaskResult by mutableStateOf("AsyncTask: Not started")
    private var coroutineResult by mutableStateOf("Coroutine: Not started")

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(className: ComponentName, service: IBinder) {
            val binder = service as MyBoundService.LocalBinder
            myBoundService = binder.getService()
            isBound = true
        }

        override fun onServiceDisconnected(arg0: ComponentName) {
            isBound = false
            myBoundService = null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        // Request permissions for Foreground Service and Notifications (Android 13+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(
                    Manifest.permission.POST_NOTIFICATIONS,
                    Manifest.permission.FOREGROUND_SERVICE
                ),
                101
            )
        }

        setContent {
            Lab5RecapServicesTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    ServiceControlUI(
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }

    private fun startBackgroundService() {
        val intent = Intent(this, MyBackgroundService::class.java)
        startService(intent)
        Toast.makeText(this, "Background Service Started", Toast.LENGTH_SHORT).show()
    }

    private fun startForegroundService() {
        val intent = Intent(this, MyForegroundService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
        Toast.makeText(this, "Foreground Service Started", Toast.LENGTH_SHORT).show()
    }

    private fun bindMyService() {
        val intent = Intent(this, MyBoundService::class.java)
        bindService(intent, connection, Context.BIND_AUTO_CREATE)
        Toast.makeText(this, "Binding to Service...", Toast.LENGTH_SHORT).show()
    }

    @Suppress("DEPRECATION")
    private fun runMyAsyncTask() {
        val task = object : AsyncTask<Unit, Int, String>() {
            override fun onPreExecute() {
                asyncTaskResult = "AsyncTask: Running..."
            }
            override fun doInBackground(vararg params: Unit?): String {
                for (i in 1..5) {
                    Thread.sleep(1000)
                    publishProgress(i)
                }
                return "AsyncTask: Finished"
            }
            override fun onProgressUpdate(vararg values: Int?) {
                asyncTaskResult = "AsyncTask: Progress ${values[0]}"
            }
            override fun onPostExecute(result: String) {
                asyncTaskResult = result
            }
        }
        task.execute()
    }

    private fun runMyCoroutine() {
        lifecycleScope.launch {
            coroutineResult = "Coroutine: Running..."
            val result = withContext(Dispatchers.Default) {
                for (i in 1..5) {
                    delay(1000)
                    withContext(Dispatchers.Main) {
                        coroutineResult = "Coroutine: Progress $i"
                    }
                }
                "Coroutine: Finished"
            }
            coroutineResult = result
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isBound) {
            unbindService(connection)
            isBound = false
        }
    }

    @Composable
    fun ServiceControlUI(modifier: Modifier = Modifier) {
        var boundCount by remember { mutableIntStateOf(0) }
        
        Column(
            modifier = modifier.fillMaxSize().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(onClick = { startBackgroundService() }) { 
                Text("Start Background Task") 
            }
            Button(onClick = { startForegroundService() }) { 
                Text("Start Foreground Service") 
            }
            
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            
            Button(onClick = { bindMyService() }) { 
                Text(if (isBound) "Service Bound" else "Bind to Service") 
            }
            Button(
                onClick = { boundCount = myBoundService?.getCurrentCount() ?: 0 },
                enabled = isBound
            ) { 
                Text("Get Bound Service Count") 
            }
            Text("Count from Service: $boundCount")
            
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            
            Button(onClick = { runMyAsyncTask() }) { 
                Text("Run AsyncTask") 
            }
            Text(asyncTaskResult)
            
            Button(onClick = { runMyCoroutine() }) { 
                Text("Run Coroutine") 
            }
            Text(coroutineResult)
        }
    }
}
