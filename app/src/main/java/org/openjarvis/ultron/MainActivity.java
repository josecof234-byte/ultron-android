package org.openjarvis.ultron;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final int REQUEST_AUDIO = 1;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private Spinner providerSpinner;
    private EditText endpointInput;
    private EditText modelInput;
    private EditText apiKeyInput;
    private EditText promptInput;
    private TextView conversationView;
    private Button sendButton;
    private SpeechRecognizer speechRecognizer;
    private TextToSpeech textToSpeech;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        textToSpeech = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                textToSpeech.setLanguage(new Locale("es", "ES"));
            }
        });
        buildInterface();
    }

    private void buildInterface() {
        int padding = dp(20);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(padding, padding, padding, padding);

        TextView title = new TextView(this);
        title.setText("Ultron");
        title.setTextSize(30);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        page.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Asistente de voz para Android · elige un modelo y habla");
        page.addView(subtitle);

        providerSpinner = new Spinner(this);
        providerSpinner.setAdapter(new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item,
                new String[]{"Ollama (local)", "OpenAI (nube)"}));
        page.addView(providerSpinner, matchWidth());
        providerSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, android.view.View view,
                                       int position, long id) {
                endpointInput.setText(position == 0
                        ? "http://10.0.2.2:11434/api/chat"
                        : "https://api.openai.com/v1/chat/completions");
                modelInput.setText(position == 0 ? "llama3.2" : "gpt-4o-mini");
                apiKeyInput.setEnabled(position != 0);
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) { }
        });

        endpointInput = addInput(page, "Endpoint del modelo");
        modelInput = addInput(page, "Modelo");
        apiKeyInput = addInput(page, "Clave API (solo OpenAI; no se guarda)");
        apiKeyInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        Button listenButton = new Button(this);
        listenButton.setText("Escuchar");
        listenButton.setOnClickListener(view -> startListening());
        actions.addView(listenButton, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        Button reminderButton = new Button(this);
        reminderButton.setText("Recordatorio");
        reminderButton.setOnClickListener(view -> createCalendarEvent());
        actions.addView(reminderButton, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        page.addView(actions);

        ScrollView conversationScroll = new ScrollView(this);
        conversationView = new TextView(this);
        conversationView.setTextSize(16);
        conversationView.setText("Hola. Pulsa Escuchar y comienza con “Ultron”, o escribe un mensaje.");
        conversationView.setPadding(0, dp(12), 0, dp(12));
        conversationScroll.addView(conversationView);
        page.addView(conversationScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        promptInput = new EditText(this);
        promptInput.setSingleLine(true);
        promptInput.setHint("Escribe tu mensaje");
        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        sendButton = new Button(this);
        sendButton.setText("Enviar");
        sendButton.setOnClickListener(view -> submitPrompt(promptInput.getText().toString()));
        bottom.addView(promptInput, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        bottom.addView(sendButton);
        page.addView(bottom);

        setContentView(page);
    }

    private EditText addInput(LinearLayout parent, String hint) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint(hint);
        parent.addView(input, matchWidth());
        return input;
    }

    private LinearLayout.LayoutParams matchWidth() {
        return new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }

    private void startListening() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQUEST_AUDIO);
            return;
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            showMessage("Este dispositivo no ofrece reconocimiento de voz.");
            return;
        }
        if (speechRecognizer != null) {
            speechRecognizer.destroy();
        }
        if (Build.VERSION.SDK_INT >= 31
                && SpeechRecognizer.isOnDeviceRecognitionAvailable(this)) {
            speechRecognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(this);
        } else {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this);
        }
        speechRecognizer.setRecognitionListener(new RecognitionListener() {
            @Override public void onReadyForSpeech(Bundle params) { showMessage("Te escucho…"); }
            @Override public void onBeginningOfSpeech() { }
            @Override public void onRmsChanged(float rmsdB) { }
            @Override public void onBufferReceived(byte[] buffer) { }
            @Override public void onEndOfSpeech() { }
            @Override public void onError(int error) {
                showMessage("No se pudo reconocer la voz. Inténtalo de nuevo.");
            }
            @Override public void onResults(Bundle results) {
                java.util.ArrayList<String> matches =
                        results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (matches == null || matches.isEmpty()) {
                    showMessage("No se reconoció ningún mensaje.");
                    return;
                }
                String spoken = matches.get(0).trim();
                if (!spoken.toLowerCase(Locale.ROOT).startsWith("ultron")) {
                    showMessage("Para activarme en esta sesión, comienza diciendo “Ultron”.");
                    return;
                }
                submitPrompt(spoken.substring("ultron".length()).trim());
            }
            @Override public void onPartialResults(Bundle partialResults) { }
            @Override public void onEvent(int eventType, Bundle params) { }
        });

        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES");
        intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false);
        speechRecognizer.startListening(intent);
    }

    private void submitPrompt(String prompt) {
        String cleanPrompt = prompt.trim();
        if (cleanPrompt.isEmpty()) {
            showMessage("Escribe o di un mensaje después de “Ultron”.");
            return;
        }
        String endpoint = endpointInput.getText().toString().trim();
        String model = modelInput.getText().toString().trim();
        String apiKey = apiKeyInput.getText().toString().trim();
        boolean ollama = providerSpinner.getSelectedItemPosition() == 0;
        if (endpoint.isEmpty() || model.isEmpty()) {
            showMessage("Indica un endpoint y un modelo.");
            return;
        }

        appendConversation("\nTú: " + cleanPrompt + "\n");
        sendButton.setEnabled(false);
        executor.execute(() -> {
            try {
                String answer = requestModel(endpoint, model, apiKey, cleanPrompt, ollama);
                runOnUiThread(() -> {
                    appendConversation("Ultron: " + answer + "\n");
                    sendButton.setEnabled(true);
                    if (textToSpeech != null) {
                        textToSpeech.speak(answer, TextToSpeech.QUEUE_FLUSH, null, "ultron-reply");
                    }
                });
            } catch (Exception exception) {
                runOnUiThread(() -> {
                    appendConversation("Ultron: No pude conectar con el modelo: "
                            + exception.getMessage() + "\n");
                    sendButton.setEnabled(true);
                });
            }
        });
        promptInput.setText("");
    }

    private String requestModel(String endpoint, String model, String apiKey,
                                String prompt, boolean ollama) throws Exception {
        URL url = new URL(endpoint);
        if (!url.getProtocol().equals("https")
                && !(ollama && url.getProtocol().equals("http"))) {
            throw new IllegalArgumentException("OpenAI requiere un endpoint HTTPS.");
        }
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        try {
            connection.setRequestMethod("POST");
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(60000);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            if (!ollama && !apiKey.isEmpty()) {
                connection.setRequestProperty("Authorization", "Bearer " + apiKey);
            }

            JSONObject payload = new JSONObject();
            payload.put("model", model);
            if (ollama) {
                JSONArray messages = new JSONArray();
                messages.put(new JSONObject().put("role", "user").put("content", prompt));
                payload.put("messages", messages);
                payload.put("stream", false);
            } else {
                payload.put("messages", new JSONArray().put(
                        new JSONObject().put("role", "user").put("content", prompt)));
            }

            try (OutputStream output = connection.getOutputStream()) {
                output.write(payload.toString().getBytes(StandardCharsets.UTF_8));
            }
            int status = connection.getResponseCode();
            InputStream stream = status >= 200 && status < 300
                    ? connection.getInputStream() : connection.getErrorStream();
            if (stream == null) {
                throw new IllegalStateException("El servidor respondió HTTP " + status + " sin detalles.");
            }
            StringBuilder response = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    response.append(line);
                }
            }
            if (status < 200 || status >= 300) {
                throw new IllegalStateException("HTTP " + status + ": " + response);
            }
            JSONObject result = new JSONObject(response.toString());
            return ollama
                    ? result.getJSONObject("message").getString("content")
                    : result.getJSONArray("choices").getJSONObject(0)
                            .getJSONObject("message").getString("content");
        } finally {
            connection.disconnect();
        }
    }

    private void createCalendarEvent() {
        Intent intent = new Intent(Intent.ACTION_INSERT);
        intent.setData(android.provider.CalendarContract.Events.CONTENT_URI);
        intent.putExtra(android.provider.CalendarContract.Events.TITLE, "Recordatorio de Ultron");
        intent.putExtra(android.provider.CalendarContract.Events.DESCRIPTION,
                "Creado desde Ultron. Edita la fecha y guarda en tu calendario.");
        try {
            startActivity(intent);
        } catch (android.content.ActivityNotFoundException exception) {
            showMessage("No se encontró una aplicación de calendario.");
        }
    }

    private void appendConversation(String text) {
        conversationView.append(text);
    }

    private void showMessage(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_AUDIO && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startListening();
        } else if (requestCode == REQUEST_AUDIO) {
            showMessage("El permiso de micrófono es necesario para dictar.");
        }
    }

    @Override
    protected void onDestroy() {
        if (speechRecognizer != null) {
            speechRecognizer.destroy();
        }
        if (textToSpeech != null) {
            textToSpeech.shutdown();
        }
        executor.shutdownNow();
        super.onDestroy();
    }
}
