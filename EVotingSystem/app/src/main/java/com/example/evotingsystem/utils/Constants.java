package com.example.evotingsystem.utils;

public class Constants {
    // Use your actual server IP
    public static final String BASE_URL = "http://192.168.130.84:8080/";

    public static final String SHARED_PREF_NAME = "EVotingPrefs";
    public static final String KEY_TOKEN = "token";
    public static final String KEY_USERNAME = "username";
    public static final String KEY_ROLE = "role";

    // Timeouts
    public static final int CONNECT_TIMEOUT = 30;
    public static final int READ_TIMEOUT = 30;
    public static final int WRITE_TIMEOUT = 30;
}