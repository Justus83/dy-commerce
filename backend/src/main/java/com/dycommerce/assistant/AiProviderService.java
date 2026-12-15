package com.dycommerce.assistant;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** One provider boundary for all DY Commerce AI features. */
@Service
public class AiProviderService {
    private static final HttpClient HTTP=HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(10)).build();
    private final ObjectMapper mapper;
    private final String provider,apiKey,model;

    public AiProviderService(ObjectMapper mapper,
            @Value("${app.ai.provider:GEMINI}") String provider,
            @Value("${app.ai.google.api-key:}") String googleApiKey,
            @Value("${app.ai.google.model:gemini-3.5-flash-lite}") String googleModel,
            @Value("${app.ai.openai.api-key:}") String openAiApiKey,
            @Value("${app.ai.openai.model:gpt-4.1-mini}") String openAiModel) {
        this.mapper=mapper;
        this.provider=provider==null?"GEMINI":provider.trim().toUpperCase(java.util.Locale.ROOT);
        if("OPENAI".equals(this.provider)){this.apiKey=openAiApiKey;this.model=openAiModel;}
        else if("GEMINI".equals(this.provider)){this.apiKey=googleApiKey;this.model=googleModel;}
        else throw new IllegalArgumentException("AI_PROVIDER must be GEMINI or OPENAI");
    }

    public boolean configured(){return apiKey!=null&&!apiKey.isBlank();}
    public String missingKeyMessage(){return "GEMINI".equals(provider)?"Set GEMINI_API_KEY from Google AI Studio to enable AI features":"Set OPENAI_API_KEY to enable AI features";}

    public Generation generate(String instructions,String input,int maxOutputTokens) {
        if(!configured())throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,missingKeyMessage());
        try {
            if("GEMINI".equals(provider)) return generateGemini(instructions,input,maxOutputTokens);
            return generateOpenAi(instructions,input,maxOutputTokens);
        } catch(ResponseStatusException ex){throw ex;}
        catch(Exception ex){throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"The configured AI provider could not complete this request");}
    }

    private Generation generateGemini(String instructions,String input,int maxOutputTokens)throws Exception {
        Map<String,Object> body=new LinkedHashMap<>();body.put("model",model);body.put("system_instruction",instructions);body.put("input",input);body.put("store",false);
        body.put("generation_config",Map.of("max_output_tokens",Math.max(1,maxOutputTokens)));
        HttpRequest request=HttpRequest.newBuilder(URI.create("https://generativelanguage.googleapis.com/v1beta/interactions"))
                .timeout(java.time.Duration.ofSeconds(45)).header("x-goog-api-key",apiKey).header("Content-Type","application/json")
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body))).build();
        HttpResponse<String> response=HTTP.send(request,HttpResponse.BodyHandlers.ofString());JsonNode json=mapper.readTree(response.body());
        if(response.statusCode()<200||response.statusCode()>=300)throw new IllegalStateException("Gemini returned HTTP "+response.statusCode());
        StringBuilder output=new StringBuilder();for(JsonNode step:json.path("steps"))if("model_output".equals(step.path("type").asString("")))for(JsonNode content:step.path("content"))if("text".equals(content.path("type").asString("")))output.append(content.path("text").asString(""));
        int inputTokens=json.path("usage").path("total_input_tokens").asInt(0),outputTokens=json.path("usage").path("total_output_tokens").asInt(0);
        return new Generation(output.toString().trim(),inputTokens,outputTokens);
    }

    private Generation generateOpenAi(String instructions,String input,int maxOutputTokens)throws Exception {
        Map<String,Object> body=Map.of("model",model,"store",false,"max_output_tokens",maxOutputTokens,"instructions",instructions,"input",java.util.List.of(Map.of("role","user","content",input)));
        HttpRequest request=HttpRequest.newBuilder(URI.create("https://api.openai.com/v1/responses")).timeout(java.time.Duration.ofSeconds(45))
                .header("Authorization","Bearer "+apiKey).header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body))).build();
        HttpResponse<String> response=HTTP.send(request,HttpResponse.BodyHandlers.ofString());JsonNode json=mapper.readTree(response.body());
        if(response.statusCode()<200||response.statusCode()>=300)throw new IllegalStateException("OpenAI returned HTTP "+response.statusCode());
        String output=json.path("output_text").asString("");if(output.isBlank())for(JsonNode item:json.path("output"))for(JsonNode content:item.path("content"))if("output_text".equals(content.path("type").asString("")))output+=content.path("text").asString("");
        return new Generation(output.trim(),json.path("usage").path("input_tokens").asInt(0),json.path("usage").path("output_tokens").asInt(0));
    }

    public record Generation(String text,int inputTokens,int outputTokens){}
}
