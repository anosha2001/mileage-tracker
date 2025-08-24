package com.example.mileagetracker;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class MainActivity extends AppCompatActivity {

    private TextView distanceText, locationText, speedText, nextAlertText;
    private Button resetButton, addDistanceButton;

    private double totalDistance;
    private double nextAlert;

    private static final int LOCATION_PERMISSION_REQUEST = 1;
    private static final String PREFS_NAME = "mileage_prefs";
    private static final String KEY_TOTAL_KM = "total_km";
    private static final String KEY_NEXT_ALERT = "next_alert";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        distanceText = findViewById(R.id.distanceText);
        locationText = findViewById(R.id.locationText);
        speedText = findViewById(R.id.speedText);
        nextAlertText = findViewById(R.id.nextAlertText);

        resetButton = findViewById(R.id.resetButton);
        addDistanceButton = findViewById(R.id.addDistanceButton);

        // Load saved values
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        totalDistance = prefs.getFloat(KEY_TOTAL_KM, 0f);
        nextAlert = prefs.getFloat(KEY_NEXT_ALERT, 4000f);

        updateUI();

        // Request permissions before starting service
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_BACKGROUND_LOCATION},
                    LOCATION_PERMISSION_REQUEST);
        } else {
            startLocationService();
        }

        // Reset distance
        resetButton.setOnClickListener(v -> {
            totalDistance = 0;
            nextAlert = 4000;
            saveProgress();
            updateUI();
        });

        // Add distance manually
        addDistanceButton.setOnClickListener(v -> showAddDistanceDialog());

        // Handle system insets
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            v.setPadding(
                    insets.getInsets(WindowInsetsCompat.Type.systemBars()).left,
                    insets.getInsets(WindowInsetsCompat.Type.systemBars()).top,
                    insets.getInsets(WindowInsetsCompat.Type.systemBars()).right,
                    insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
            );
            return insets;
        });
    }

    private void startLocationService() {
        Intent serviceIntent = new Intent(this, LocationService.class);
        startForegroundService(serviceIntent);
    }

    private void updateUI() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        totalDistance = prefs.getFloat(KEY_TOTAL_KM, 0f);
        nextAlert = prefs.getFloat(KEY_NEXT_ALERT, 4000f);

        distanceText.setText("Total Distance: " + String.format("%.2f", totalDistance) + " km");
        nextAlertText.setText("Next Alert at: " + (int) nextAlert + " km");

        // Optional: show last known values (saved by service)
        locationText.setText(prefs.getString("last_location", "Current Location: Unknown"));
        speedText.setText(prefs.getString("last_speed", "Current Speed: 0 km/h"));
    }

    private void saveProgress() {
        SharedPreferences.Editor editor = getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit();
        editor.putFloat(KEY_TOTAL_KM, (float) totalDistance);
        editor.putFloat(KEY_NEXT_ALERT, (float) nextAlert);
        editor.apply();
    }

    private void showAddDistanceDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Add Distance");

        final EditText input = new EditText(this);
        input.setHint("Enter km to add");
        builder.setView(input);

        builder.setPositiveButton("Add", (dialog, which) -> {
            try {
                double extra = Double.parseDouble(input.getText().toString());
                totalDistance += extra;
                saveProgress();
                updateUI();
            } catch (NumberFormatException ignored) {
            }
        });

        builder.setNegativeButton("Cancel", (dialog, which) -> dialog.cancel());
        builder.show();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == LOCATION_PERMISSION_REQUEST &&
                grantResults.length > 0 &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startLocationService();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateUI(); // refresh whenever activity comes back
    }
}
