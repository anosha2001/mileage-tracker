package com.example.mileagetracker;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;

public class LocationService extends Service {

    private FusedLocationProviderClient fusedLocationClient;
    private Location lastLocation;

    private double totalDistance;
    private double nextAlert;

    private static final String CHANNEL_ID = "MileageTrackerChannel";
    private static final String PREFS_NAME = "mileage_prefs";
    private static final String KEY_TOTAL_KM = "total_km";
    private static final String KEY_NEXT_ALERT = "next_alert";

    @Override
    public void onCreate() {
        super.onCreate();

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        // Load saved values
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        totalDistance = prefs.getFloat(KEY_TOTAL_KM, 0f);
        nextAlert = prefs.getFloat(KEY_NEXT_ALERT, 4000f);

        createNotificationChannel();
        // Start as a Foreground Service with a notification
        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Mileage Tracker")
                .setContentText("Tracking distance in background…")
                .setSmallIcon(R.drawable.ic_launcher_foreground) // ✅ add your own icon in res/drawable
                .setOngoing(true)
                .build();

        startForeground(1, notification);

        startTracking();
    }

    private void startTracking() {
        LocationRequest locationRequest = new LocationRequest.Builder(
                Priority.PRIORITY_HIGH_ACCURACY, 5000 // 5 sec updates
        ).build();

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
                ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            stopSelf();
            return;
        }

        fusedLocationClient.requestLocationUpdates(locationRequest, new LocationCallback() {
            @Override
            public void onLocationResult(@NonNull LocationResult locationResult) {
                for (Location location : locationResult.getLocations()) {
                    handleNewLocation(location);
                }
            }
        }, getMainLooper());
    }

    private void handleNewLocation(Location location) {
        double lat = location.getLatitude();
        double lon = location.getLongitude();
        double speedKmh = location.getSpeed() * 3.6;

        // Save last location + speed for UI
        SharedPreferences.Editor editor = getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit();
        editor.putString("last_location", "Current Location: " + lat + ", " + lon);
        editor.putString("last_speed", "Current Speed: " + String.format("%.1f", speedKmh) + " km/h");

        if (lastLocation != null && speedKmh >= 10.0) { // ignore walking speeds
            double distance = lastLocation.distanceTo(location) / 1000.0; // km
            totalDistance += distance;
            editor.putFloat(KEY_TOTAL_KM, (float) totalDistance);

            checkMilestone();
        }

        editor.putFloat(KEY_NEXT_ALERT, (float) nextAlert);
        editor.apply();

        lastLocation = location;
    }

    private void checkMilestone() {
        if (totalDistance >= nextAlert) {
            sendMilestoneNotification((int) nextAlert);
            nextAlert += 4000;
            saveProgress();
        }
    }

    private void saveProgress() {
        SharedPreferences.Editor editor = getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit();
        editor.putFloat(KEY_TOTAL_KM, (float) totalDistance);
        editor.putFloat(KEY_NEXT_ALERT, (float) nextAlert);
        editor.apply();
    }

    private void sendMilestoneNotification(int milestone) {
        NotificationManager manager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Mileage Tracker")
                .setContentText("🎉 You’ve reached " + milestone + " km!")
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .build();
        manager.notify(milestone, notification);
    }

    private Notification buildNotification(String content) {
        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Mileage Tracker Running")
                .setContentText(content)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setOngoing(true)
                .build();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Mileage Tracker Channel",
                    NotificationManager.IMPORTANCE_LOW
            );
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null; // not a bound service
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Log.d("MileageService", "🚀 LocationService started");
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        Log.d("MileageService", "❌ LocationService stopped");
    }

}

