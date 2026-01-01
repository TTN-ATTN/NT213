package com.example.vulnerablebank;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    private TextView balanceTextView;
    private EditText recipientEditText;
    private EditText amountEditText;
    private Button transferButton;

    private SharedPreferences preferences;
    private double currentBalance = 10000.00; // Default balance
    private boolean isLoggedIn = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        preferences = PreferenceManager.getDefaultSharedPreferences(this);

        balanceTextView = findViewById(R.id.balance_text);
        recipientEditText = findViewById(R.id.recipient_edit);
        amountEditText = findViewById(R.id.amount_edit);
        transferButton = findViewById(R.id.transfer_button);

        // Check if logged in
        isLoggedIn = preferences.getBoolean("is_logged_in", false);
        if (!isLoggedIn) {
            showLoginDialog();
        } else {
            loadBalance();
            setupUI();
        }

        handleDeepLink(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleDeepLink(intent);
    }

    private void showLoginDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Login");

        View dialogView = getLayoutInflater().inflate(R.layout.login_dialog, null);
        builder.setView(dialogView);

        builder.setMessage("Enter credentials (demo: any input works)");
        builder.setPositiveButton("Login", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                // Fake login success
                isLoggedIn = true;
                preferences.edit().putBoolean("is_logged_in", true).apply();
                loadBalance();
                setupUI();
            }
        });
        builder.setCancelable(false);
        builder.show();
    }

    private void loadBalance() {
        currentBalance = Double.longBitsToDouble(preferences.getLong("balance", Double.doubleToLongBits(1000.00)));
        balanceTextView.setText(String.format("Balance: $%.2f", currentBalance));
    }

    private void setupUI() {
        transferButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String recipient = recipientEditText.getText().toString();
                String amountStr = amountEditText.getText().toString();
                if (!recipient.isEmpty() && !amountStr.isEmpty()) {
                    try {
                        double amount = Double.parseDouble(amountStr);

                        if (amount > 0 && amount <= currentBalance) {
                            confirmTransfer(recipient, amount);
                        } else {
                            Toast.makeText(MainActivity.this, "Error: Insufficient funds or invalid amount.", Toast.LENGTH_SHORT).show();
                        }
                    } catch (NumberFormatException e) {
                        Toast.makeText(MainActivity.this, "Error: Please enter a valid number.", Toast.LENGTH_SHORT).show();
                    }
                } else {
                    // FIX: This 'else' block was missing, causing the silent failure!
                    Toast.makeText(MainActivity.this, "Please fill in BOTH Recipient and Amount.", Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void confirmTransfer(final String recipient, final double amount) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Confirm Transfer");
        builder.setMessage(String.format("Transfer $%.2f to %s?", amount, recipient));
        builder.setPositiveButton("Yes", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                performTransfer(recipient, amount);
            }
        });
        builder.setNegativeButton("No", null);
        builder.show();
    }

    private void handleDeepLink(Intent intent) {
        if (intent != null && Intent.ACTION_VIEW.equals(intent.getAction()) && isLoggedIn) {
            Uri uri = intent.getData();
            if (uri != null && "vulnerablebank".equals(uri.getScheme()) && "transfer".equals(uri.getHost())) {
                String recipient = uri.getQueryParameter("recipient");
                String amountStr = uri.getQueryParameter("amount");

                if (recipient != null && amountStr != null) {
                    try {
                        double amount = Double.parseDouble(amountStr);
                        if (amount > 0 && amount <= currentBalance) {
                            // VULNERABILITY: thực hiện chuyển tiền mà không cần confirm!
//                            performTransfer(recipient, amount);
                            // Fix: coi deep link như là "intent để xử lý" thay vì "lệnh chạy trực tiếp"
                            recipientEditText.setText(recipient);
                            amountEditText.setText(amountStr);
                            confirmTransfer(recipient, amount);
                        } else {
                            Toast.makeText(this, "Invalid amount or insufficient balance", Toast.LENGTH_SHORT).show();
                        }
                    } catch (NumberFormatException e) {
                        Toast.makeText(this, "Invalid amount", Toast.LENGTH_SHORT).show();
                    }
                }
            }
        }
    }

    private void performTransfer(String recipient, double amount) {
        currentBalance -= amount;
        preferences.edit().putLong("balance", Double.doubleToLongBits(currentBalance)).apply();
        balanceTextView.setText(String.format("Balance: $%.2f", currentBalance));
        String message = String.format("Transferred $%.2f to %s", amount, recipient);
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();

    }
}

//adb shell am start -S -W -a android.intent.action.VIEW -d "vulnerablebank://transfer?recipient=HackerGroup\&amount=333" com.example.vulnerablebank