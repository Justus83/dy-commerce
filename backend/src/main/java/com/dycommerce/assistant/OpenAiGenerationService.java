package com.dycommerce.assistant;

import com.dycommerce.subscriptions.BusinessUsageService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

@Service
public class OpenAiGenerationService {
    private final JdbcTemplate jdbc;
    private final BusinessUsageService usage;
    private final AiProviderService ai;

    public OpenAiGenerationService(JdbcTemplate jdbc,ObjectMapper mapper,BusinessUsageService usage,AiProviderService ai){
        this.jdbc=jdbc;this.usage=usage;this.ai=ai;
    }

    public String generate(UUID businessId,UUID userId,String task,String input,int maxOutputTokens){
        UUID auditId=UUID.randomUUID();String requestHash=sha256(task+"\n"+input);String reference="AI-"+auditId;boolean reserved=false;
        Integer recent=jdbc.queryForObject("SELECT COUNT(*) FROM business_ai_audit WHERE business_id=? AND user_id=? AND created_at>=DATE_SUB(CURRENT_TIMESTAMP,INTERVAL 1 MINUTE)",Integer.class,businessId.toString(),userId.toString());
        if(recent!=null&&recent>=10){audit(auditId,businessId,userId,requestHash,null,0,0,"BLOCKED");throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Assistant limit reached. Wait a minute before asking again.");}
        if(!ai.configured()){audit(auditId,businessId,userId,requestHash,null,0,0,"FAILED");throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,ai.missingKeyMessage());}
        try{
            long estimate=Math.max(1,(task.length()+input.length())/3+maxOutputTokens);
            usage.reserveAiTokens(businessId,estimate,reference);reserved=true;
            AiProviderService.Generation generated=ai.generate(task,input,maxOutputTokens);String output=generated.text();
            if(output.isBlank())throw new IllegalStateException("AI returned no structured content");
            int inputTokens=generated.inputTokens(),outputTokens=generated.outputTokens();
            usage.settleAiTokens(businessId,Math.max(1,inputTokens+outputTokens),reference);reserved=false;
            audit(auditId,businessId,userId,requestHash,sha256(output),inputTokens,outputTokens,"SUCCEEDED");return output;
        }catch(ResponseStatusException ex){if(reserved)usage.cancelAiTokens(businessId,reference);audit(auditId,businessId,userId,requestHash,null,0,0,ex.getStatusCode().value()==429?"BLOCKED":"FAILED");throw ex;}
        catch(Exception ex){if(reserved)usage.cancelAiTokens(businessId,reference);audit(auditId,businessId,userId,requestHash,null,0,0,"FAILED");throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"AI could not prepare this draft. Existing business records were not changed.");}
    }

    public String generateForCustomer(UUID businessId,String task,String input,int maxOutputTokens){
        UUID auditId=UUID.randomUUID();String requestHash=sha256(task+"\n"+input);String reference="AI-CUSTOMER-"+auditId;boolean reserved=false;
        if(!ai.configured()){customerAudit(auditId,businessId,requestHash,null,0,0,"FAILED");throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,ai.missingKeyMessage());}
        try{
            long estimate=Math.max(1,(task.length()+input.length())/3+maxOutputTokens);usage.reserveAiTokens(businessId,estimate,reference);reserved=true;
            AiProviderService.Generation generated=ai.generate(task,input,maxOutputTokens);String output=generated.text();if(output.isBlank())throw new IllegalStateException("AI returned no recommendation draft");int inputTokens=generated.inputTokens(),outputTokens=generated.outputTokens();usage.settleAiTokens(businessId,Math.max(1,inputTokens+outputTokens),reference);reserved=false;customerAudit(auditId,businessId,requestHash,sha256(output),inputTokens,outputTokens,"SUCCEEDED");return output;
        }catch(ResponseStatusException ex){if(reserved)usage.cancelAiTokens(businessId,reference);customerAudit(auditId,businessId,requestHash,null,0,0,ex.getStatusCode().value()==429?"BLOCKED":"FAILED");throw ex;}
        catch(Exception ex){if(reserved)usage.cancelAiTokens(businessId,reference);customerAudit(auditId,businessId,requestHash,null,0,0,"FAILED");throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"The store assistant could not prepare recommendations");}
    }

    private void audit(UUID id,UUID business,UUID user,String requestHash,String responseHash,int input,int output,String status){jdbc.update("INSERT INTO business_ai_audit(id,business_id,user_id,request_hash,response_hash,input_tokens,output_tokens,status) VALUES(?,?,?,?,?,?,?,?)",id.toString(),business.toString(),user.toString(),requestHash,responseHash,input,output,status);}
    private void customerAudit(UUID id,UUID business,String requestHash,String responseHash,int input,int output,String status){jdbc.update("INSERT INTO business_customer_ai_audit(id,business_id,request_hash,response_hash,input_tokens,output_tokens,status) VALUES(?,?,?,?,?,?,?)",id.toString(),business.toString(),requestHash,responseHash,input,output,status);}
    private String sha256(String value){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));}catch(Exception ex){throw new IllegalStateException(ex);}}
}
