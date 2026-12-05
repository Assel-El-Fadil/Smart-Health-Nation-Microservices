package com.g5.scribe.client;
public interface SpeechToTextClient { String transcribe(byte[] audio,String contentType); }