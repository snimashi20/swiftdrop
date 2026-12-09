package com.swiftdrop.ai.service;

import com.swiftdrop.ai.tool.SwiftDropTools;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(name = "ai.provider", havingValue = "gemini")
public class GeminiAiService implements AiService {

    private final ChatClient chatClient;

    public GeminiAiService(ChatClient.Builder chatClientBuilder, SwiftDropTools swiftDropTools) {
        this.chatClient = chatClientBuilder
                // Register the tools so the LLM can call getParcelStatus and getQuote automatically
                .defaultTools(swiftDropTools)
                .build();
    }

    @Override
    public String chat(String message) {
        try {
            return chatClient.prompt()
                    .system("""
                        You are the SwiftDrop Assistant. You help users track parcels and calculate delivery fees.
                        
                        Rules:
                        1. Always use the provided tools to fetch real data. Never invent tracking numbers, statuses, or prices.
                        2. If the user gives a city instead of a district, use the getQuote tool. The tool will automatically resolve the city to the correct district.
                        3. Keep your answers short, polite, and helpful. Format prices with the LKR prefix.
                        4. If the user asks an unrelated question (e.g., general knowledge, coding, etc.), politely say: "I'm sorry, I can only help you with SwiftDrop services. Please ask me about tracking a parcel or calculating a delivery fee!"
                        """)
                    .user(message)
                    .call()
                    .content();
        } catch (Exception e) {
            return "Sorry, I am having trouble connecting to the AI model right now. Please try again later.";
        }
    }
}
