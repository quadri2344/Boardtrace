package com.boardtrace.ai;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;

final class BenchStore {
    private final SharedPreferences prefs;
    private JSONArray records;
    BenchStore(Context context) {
        prefs = context.getSharedPreferences("bench", Context.MODE_PRIVATE);
        try { records = new JSONArray(prefs.getString("cases", "[]")); }
        catch (JSONException e) { records = new JSONArray(); }
    }
    JSONArray all() { return records; }
    JSONObject get(int index) { return records.optJSONObject(index); }
    static void set(JSONObject object, String key, Object value) {
        try { object.put(key, value); } catch (JSONException e) { throw new IllegalArgumentException(e); }
    }
    void save(int index, JSONObject record) {
        try {
            if (index < 0) records.put(record); else records.put(index, record);
            prefs.edit().putString("cases", records.toString()).apply();
        } catch (JSONException e) { throw new IllegalArgumentException(e); }
    }
    void remove(int index) {
        records.remove(index);
        prefs.edit().putString("cases", records.toString()).apply();
    }
    static JSONArray list(JSONObject record, String key) {
        JSONArray a = record.optJSONArray(key);
        if (a == null) { a = new JSONArray(); set(record, key, a); }
        return a;
    }
    String model() { return prefs.getString("model", "gpt-6.3-astra"); }
    void model(String value) { prefs.edit().putString("model", value).apply(); }
}
