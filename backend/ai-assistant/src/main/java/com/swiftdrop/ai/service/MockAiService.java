package com.swiftdrop.ai.service;

import com.swiftdrop.ai.tool.SwiftDropTools;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@ConditionalOnProperty(name = "ai.provider", havingValue = "mock", matchIfMissing = true)
public class MockAiService implements AiService {

    private final SwiftDropTools tools;

    private static final Pattern TRACKING = Pattern.compile("\\b(SD[A-Z0-9]{10})\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern WEIGHT = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*kg", Pattern.CASE_INSENSITIVE);
    private static final Pattern FEE_PATTERN = Pattern.compile("\"fee\":(\\d+(?:\\.\\d+)?)");

    private static final Pattern STATUS_PATTERN = Pattern.compile("\"status\":\"([^\"]+)\"");
    private static final Pattern CITY_PATTERN = Pattern.compile("\"dropoffCity\":\"([^\"]+)\"");

    public MockAiService(SwiftDropTools tools) {
        this.tools = tools;
    }

    @Override
    public String chat(String message) {
        String[] sentences = message.split("[?.!]");
        String lastSentence = sentences[sentences.length - 1].trim().toLowerCase();
        if (lastSentence.isEmpty() && sentences.length > 1) {
            lastSentence = sentences[sentences.length - 2].trim().toLowerCase();
        }

        // 1. Check for Tracking
        Matcher trackingMatcher = TRACKING.matcher(lastSentence.toUpperCase());
        String lastTracking = null;
        while (trackingMatcher.find()) {
            lastTracking = trackingMatcher.group(1);
        }

        if (lastTracking != null) {
            return handleTracking(lastTracking);
        }

        // 2. Check for Quote
        if (lastSentence.contains("cost") || lastSentence.contains("price") || lastSentence.contains("fee")
                || lastSentence.contains("quote") || lastSentence.contains("how much") 
                || lastSentence.contains("kg") || lastSentence.contains("to send") 
                || lastSentence.contains(" to ") || lastSentence.contains("from")) {
            return handleQuote(message);
        }

        // 3. Fallback
        if (lastSentence.equals("hi") || lastSentence.equals("hello") || lastSentence.equals("hey") 
                || lastSentence.equals("help") || lastSentence.equals("good morning") || lastSentence.equals("good evening")) {
            return "Hi! I am the SwiftDrop Assistant. I can help you track a parcel (give me a tracking number like SD7K2M9QX4LP) "
                    + "or estimate a delivery fee (say something like 'how much to send 2kg from Colombo to Kandy').";
        }

        return "I'm sorry, I can only help you with SwiftDrop services. Please ask me about tracking a parcel or calculating a delivery fee!";
    }

    private String handleTracking(String trackingNumber) {
        String rawStatus = tools.getParcelStatus(trackingNumber);
        
        if (rawStatus.equals("NOT_FOUND") || rawStatus.contains("not found") || rawStatus.isBlank()) {
            return "I could not find a parcel with tracking number " + trackingNumber + ". Please check the number.";
        }

        Matcher statusMatcher = STATUS_PATTERN.matcher(rawStatus);
        Matcher cityMatcher = CITY_PATTERN.matcher(rawStatus);
        
        if (statusMatcher.find()) {
            String status = statusMatcher.group(1).replace("_", " ").toLowerCase();
            String city = cityMatcher.find() ? cityMatcher.group(1) : "its destination";
            return "Parcel " + trackingNumber + " is currently **" + status + "** and is on its way to " + city + ".";
        }
        
        return "Here is the status for " + trackingNumber + ": " + rawStatus;
    }

    private String handleQuote(String fullMessage) {
        String lowerMessage = fullMessage.toLowerCase();

        // 1. Find the weight (gets the LAST one mentioned)
        Matcher weightMatcher = WEIGHT.matcher(lowerMessage);
        if (!weightMatcher.find()) {
            return "Please tell me the weight in kg (e.g., '2kg').";
        }
        String lastWeightStr = weightMatcher.group(1);
        while (weightMatcher.find()) {
            lastWeightStr = weightMatcher.group(1);
        }
        double weight = Double.parseDouble(lastWeightStr);

        // 2. Clean the ENTIRE message history to find the route
        String clean = lowerMessage
                .replaceAll("what about", "")
                .replaceAll("how about", "")
                .replaceAll("what is", "")
                .replaceAll("how much", "")
                .replaceAll("to send", "")
                .replaceAll("send", "")
                .replaceAll("a parcel", "")
                .replaceAll("parcel", "")
                .replaceAll("package", "")
                .replaceAll("cost", "")
                .replaceAll("price", "")
                .replaceAll("fee", "")
                .replaceAll("quote", "")
                .replaceAll(" for ", " ")
                .replaceAll("the", "")
                .replaceAll("\\d+(?:\\.\\d+)?\\s*kg", "")
                .replaceAll("\\.", " ")
                .replaceAll("\\s+", " ")
                .trim();
                
        String fromRaw = null;
        String toRaw = null;

        int fromIndex = clean.indexOf("from ");
        int toIndex = clean.lastIndexOf(" to ");

        if (fromIndex != -1 && toIndex != -1 && toIndex > fromIndex) {
            fromRaw = clean.substring(fromIndex + 5, toIndex).trim();
            toRaw = clean.substring(toIndex + 4).trim();
        } else {
            int toIndexFallback = clean.lastIndexOf(" to ");
            if (toIndexFallback != -1) {
                fromRaw = clean.substring(0, toIndexFallback).trim();
                toRaw = clean.substring(toIndexFallback + 4).trim();
            }
        }

        if (fromRaw == null || toRaw == null || fromRaw.isEmpty() || toRaw.isEmpty()) {
            return "Please specify the pickup and dropoff cities (e.g., 'from Kelaniya to Colombo').";
        }

        toRaw = toRaw.split(" for | with |\\?")[0].trim();

        String fromDistrict = tools.resolveDistrict(fromRaw);
        String toDistrict = tools.resolveDistrict(toRaw);

        if ("Outside Sri Lanka".equalsIgnoreCase(fromDistrict) || "Outside Sri Lanka".equalsIgnoreCase(toDistrict)) {
            return "Sorry, SwiftDrop only operates within Sri Lanka. We cannot deliver to or from international locations.";
        }

        String jsonResponse = tools.getQuote(capitalize(fromDistrict), capitalize(toDistrict), "S", weight);

        Matcher feeMatcher = FEE_PATTERN.matcher(jsonResponse);
        if (feeMatcher.find()) {
            String fee = feeMatcher.group(1);
            return "The estimated delivery fee for a " + weight + "kg parcel from " + capitalize(fromRaw) + " to " + capitalize(toRaw) + " is LKR " + fee + ".";
        }

        return "I couldn't calculate the fee. The core API said: " + jsonResponse;
    }

    private String capitalize(String str) {
        if (str == null || str.isEmpty()) return str;
        return str.substring(0, 1).toUpperCase() + str.substring(1).toLowerCase();
    }
}
