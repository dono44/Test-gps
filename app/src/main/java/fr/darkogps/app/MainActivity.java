package fr.darkogps.app;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Looper;
import android.view.Gravity;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.widget.*;
import android.text.TextUtils;
import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;

import org.json.JSONArray;
import org.json.JSONObject;
import org.maplibre.android.MapLibre;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.camera.CameraPosition;
import org.maplibre.android.maps.MapView;
import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.Style;
import org.maplibre.android.annotations.MarkerOptions;
import org.maplibre.android.annotations.PolylineOptions;

import java.net.HttpURLConnection;
import java.net.URLEncoder;
import java.net.URL;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity implements LocationListener {
    private static final int REQ_LOCATION = 44;
    private static final String MAP_STYLE = "https://tiles.openfreemap.org/styles/liberty";
    // Public OSRM demo endpoint: suitable for testing, not guaranteed for production.
    private static final String ROUTING_URL = "https://router.project-osrm.org";
    private MapView mapView;
    private MapLibreMap map;
    private LocationManager locationManager;
    private Location lastLocation;
    private TextView speedText, streetText, statusText;
    private EditText searchBox;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private boolean firstFix = true;

    @Override public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        MapLibre.getInstance(this);
        buildScreen();
        mapView.onCreate(savedInstanceState);
        mapView.getMapAsync(m -> {
            map = m;
            map.setStyle(new Style.Builder().fromUri(MAP_STYLE), style -> {
                map.getUiSettings().setCompassEnabled(true);
                map.getUiSettings().setLogoEnabled(true);
                map.getUiSettings().setAttributionEnabled(true);
                map.setCameraPosition(new CameraPosition.Builder()
                    .target(new LatLng(46.85, -1.55)).zoom(12.0).build());
                requestLocationPermission();
            });
        });
    }

    private void buildScreen() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.WHITE);
        mapView = new MapView(this);
        root.addView(mapView, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(12), dp(12), dp(12), dp(12));
        top.setBackground(roundBg(Color.WHITE, 28));
        top.setElevation(dp(8));
        TextView brand = new TextView(this);
        brand.setText("DARKO GPS");
        brand.setTextColor(Color.rgb(20, 35, 45));
        brand.setTextSize(18);
        brand.setTypeface(null, 1);
        brand.setPadding(dp(12), 0, dp(8), 0);
        top.addView(brand);
        searchBox = new EditText(this);
        searchBox.setSingleLine(true);
        searchBox.setTextSize(15);
        searchBox.setHint("Où va-t-on ?");
        searchBox.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        searchBox.setBackgroundColor(Color.TRANSPARENT);
        top.addView(searchBox, new LinearLayout.LayoutParams(0, dp(48), 1));
        Button go = pillButton("GO", "#18B86A");
        top.addView(go);
        go.setOnClickListener(v -> searchDestination());
        searchBox.setOnEditorActionListener((v, action, event) -> {
            if (action == EditorInfo.IME_ACTION_SEARCH) { searchDestination(); return true; }
            return false;
        });
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(-1, dp(72), Gravity.TOP);
        tp.setMargins(dp(12), dp(12), dp(12), 0);
        root.addView(top, tp);

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setPadding(dp(14), dp(10), dp(14), dp(18));
        bottom.setBackground(roundBg(Color.WHITE, 26));
        bottom.setElevation(dp(12));

        LinearLayout info = new LinearLayout(this);
        info.setGravity(Gravity.CENTER_VERTICAL);
        info.setOrientation(LinearLayout.HORIZONTAL);

        speedText = new TextView(this);
        speedText.setText("0\nkm/h");
        speedText.setGravity(Gravity.CENTER);
        speedText.setTextColor(Color.WHITE);
        speedText.setTextSize(17);
        speedText.setTypeface(null, 1);
        speedText.setBackground(roundBg(Color.rgb(39, 49, 60), 100));
        info.addView(speedText, new LinearLayout.LayoutParams(dp(76), dp(76)));

        streetText = new TextView(this);
        streetText.setText("En attente du GPS");
        streetText.setTextColor(Color.rgb(25, 30, 35));
        streetText.setTextSize(17);
        streetText.setTypeface(null, 1);
        streetText.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams stp = new LinearLayout.LayoutParams(0, dp(58), 1);
        stp.setMargins(dp(10), 0, dp(10), 0);
        info.addView(streetText, stp);

        Button center = pillButton("◎", "#F5D735");
        center.setTextColor(Color.BLACK);
        info.addView(center, new LinearLayout.LayoutParams(dp(62), dp(62)));
        center.setOnClickListener(v -> centerOnMe());

        bottom.addView(info);
        statusText = new TextView(this);
        statusText.setText("Carte OpenStreetMap · DARKO GPS");
        statusText.setTextColor(Color.GRAY);
        statusText.setTextSize(11);
        statusText.setGravity(Gravity.CENTER);
        statusText.setPadding(0, dp(8), 0, 0);
        bottom.addView(statusText);

        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(-1, dp(126), Gravity.BOTTOM);
        bp.setMargins(dp(10), 0, dp(10), dp(14));
        root.addView(bottom, bp);
        setContentView(root);
    }

    private android.graphics.drawable.GradientDrawable roundBg(int color, int radius) {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setColor(color); d.setCornerRadius(dp(radius)); return d;
    }
    private Button pillButton(String text, String color) {
        Button b = new Button(this); b.setText(text); b.setTextColor(Color.WHITE);
        b.setTextSize(14); b.setTypeface(null, 1); b.setAllCaps(false);
        b.setBackground(roundBg(Color.parseColor(color), 22));
        return b;
    }
    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + 0.5f); }

    private void requestLocationPermission() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_LOCATION);
        } else startLocation();
    }
    private void startLocation() {
        try {
            locationManager = (LocationManager)getSystemService(LOCATION_SERVICE);
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
                ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) return;
            Location last = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER);
            if (last == null) last = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
            if (last != null) onLocationChanged(last);
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 2, this, Looper.getMainLooper());
            locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 3000, 5, this, Looper.getMainLooper());
            statusText.setText("GPS actif · recherche du signal…");
        } catch (Exception e) { statusText.setText("GPS indisponible : " + e.getMessage()); }
    }
    @Override public void onLocationChanged(@NonNull Location loc) {
        lastLocation = loc;
        float kmh = loc.hasSpeed() ? loc.getSpeed() * 3.6f : 0f;
        speedText.setText(String.format(Locale.FRANCE, "%.0f\nkm/h", kmh));
        if (firstFix && map != null) { centerOnMe(); firstFix = false; }
        streetText.setText("Position GPS détectée");
        statusText.setText(String.format(Locale.FRANCE, "Précision GPS : %.0f m", loc.getAccuracy()));
    }
    private void centerOnMe() {
        if (map == null || lastLocation == null) return;
        LatLng p = new LatLng(lastLocation.getLatitude(), lastLocation.getLongitude());
        map.animateCamera(org.maplibre.android.camera.CameraUpdateFactory.newLatLngZoom(p, 17));
        map.addMarker(new MarkerOptions().position(p).title("Ma position"));
    }
    private void searchDestination() {
        String q = searchBox.getText().toString().trim();
        if (TextUtils.isEmpty(q)) { searchBox.setError("Saisis une destination"); return; }
        ((InputMethodManager)getSystemService(Context.INPUT_METHOD_SERVICE))
            .hideSoftInputFromWindow(searchBox.getWindowToken(), 0);
        statusText.setText("Recherche de la destination…");
        worker.execute(() -> {
            try {
                String url = "https://nominatim.openstreetmap.org/search?format=jsonv2&limit=1&q=" + URLEncoder.encode(q, "UTF-8");
                HttpURLConnection c = (HttpURLConnection)new URL(url).openConnection();
                c.setRequestProperty("User-Agent", "DARKO-GPS/1.0 (Android navigation app)");
                c.setConnectTimeout(12000); c.setReadTimeout(12000);
                String body = read(c);
                JSONArray a = new JSONArray(body);
                if (a.length() == 0) throw new Exception("Destination introuvable");
                JSONObject item = a.getJSONObject(0);
                double lat = item.getDouble("lat"), lon = item.getDouble("lon");
                String label = item.optString("display_name", q);
                runOnUiThread(() -> {
                    LatLng dest = new LatLng(lat, lon);
                    map.animateCamera(org.maplibre.android.camera.CameraUpdateFactory.newLatLngZoom(dest, 14));
                    map.addMarker(new MarkerOptions().position(dest).title(label));
                    streetText.setText("Destination : " + q);
                    statusText.setText("Destination trouvée · calcul de l’itinéraire…");
                    if (lastLocation != null) requestRoute(lastLocation.getLongitude(), lastLocation.getLatitude(), lon, lat);
                    else statusText.setText("Destination trouvée · attends le signal GPS pour calculer le trajet");
                });
            } catch (Exception e) { runOnUiThread(() -> statusText.setText("Recherche impossible : " + e.getMessage())); }
        });
    }
    private void requestRoute(double fromLon, double fromLat, double toLon, double toLat) {
        worker.execute(() -> {
            try {
                String u = ROUTING_URL + "/route/v1/driving/" + fromLon + "," + fromLat + ";" + toLon + "," + toLat + "?overview=full&geometries=geojson";
                HttpURLConnection c = (HttpURLConnection)new URL(u).openConnection();
                c.setRequestProperty("User-Agent", "DARKO-GPS/1.0");
                c.setConnectTimeout(15000); c.setReadTimeout(15000);
                JSONObject json = new JSONObject(read(c));
                JSONArray coords = json.getJSONArray("routes").getJSONObject(0).getJSONObject("geometry").getJSONArray("coordinates");
                List<LatLng> points = new ArrayList<>();
                for (int i=0; i<coords.length(); i++) {
                    JSONArray xy = coords.getJSONArray(i);
                    points.add(new LatLng(xy.getDouble(1), xy.getDouble(0)));
                }
                JSONObject route = json.getJSONArray("routes").getJSONObject(0);
                double km = route.getDouble("distance") / 1000.0;
                int mins = (int)Math.round(route.getDouble("duration") / 60.0);
                runOnUiThread(() -> {
                    if (map != null && !points.isEmpty()) {
                        map.addPolyline(new PolylineOptions().addAll(points).color(Color.rgb(24, 145, 245)).width(6));
                        statusText.setText(String.format(Locale.FRANCE, "Itinéraire : %.1f km · environ %d min", km, mins));
                    }
                });
            } catch (Exception e) { runOnUiThread(() -> statusText.setText("Calcul du trajet indisponible : " + e.getMessage())); }
        });
    }
    private String read(HttpURLConnection c) throws Exception {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"))) {
            StringBuilder b = new StringBuilder(); String line;
            while ((line = r.readLine()) != null) b.append(line);
            return b.toString();
        } finally { c.disconnect(); }
    }
    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == REQ_LOCATION && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) startLocation();
        else if (requestCode == REQ_LOCATION) statusText.setText("Autorise la localisation pour utiliser le GPS.");
    }
    @Override public void onStatusChanged(String p, int s, Bundle b) {}
    @Override public void onProviderEnabled(String p) {}
    @Override public void onProviderDisabled(String p) {}
    @Override protected void onStart() { super.onStart(); if (mapView != null) mapView.onStart(); }
    @Override protected void onResume() { super.onResume(); if (mapView != null) mapView.onResume(); }
    @Override protected void onPause() { if (mapView != null) mapView.onPause(); super.onPause(); }
    @Override protected void onStop() { if (mapView != null) mapView.onStop(); super.onStop(); }
    @Override protected void onDestroy() {
        if (locationManager != null) try { locationManager.removeUpdates(this); } catch (Exception ignored) {}
        worker.shutdownNow();
        if (mapView != null) mapView.onDestroy();
        super.onDestroy();
    }
    @Override public void onLowMemory() { super.onLowMemory(); if (mapView != null) mapView.onLowMemory(); }
}
