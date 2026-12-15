package com.dycommerce.security;

import java.io.IOException;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

/** Process-local abuse guard for public entry points. Use a shared gateway limiter for multi-instance deployments. */
public class PublicEndpointRateLimitFilter extends OncePerRequestFilter {
    private static final long WINDOW_MS=60_000L;
    private final Map<String,Window> windows=new LinkedHashMap<>(256,0.75f,true);

    @Override
    protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain)
            throws ServletException,IOException {
        Limit limit=limit(request.getMethod(),request.getRequestURI());
        if(limit==null){chain.doFilter(request,response);return;}
        String key=request.getRemoteAddr()+"|"+limit.name();
        if(!allow(key,limit.max())){
            response.setStatus(429);response.setHeader("Retry-After","60");response.setContentType("application/json");response.setCharacterEncoding("UTF-8");
            response.getWriter().write("{\"message\":\"Too many requests. Please wait before trying again.\"}");return;
        }
        chain.doFilter(request,response);
    }

    private synchronized boolean allow(String key,int maximum){
        long now=System.currentTimeMillis();Window window=windows.get(key);
        if(window==null||now-window.startedAt()>=WINDOW_MS){windows.put(key,new Window(now,1));prune(now);return true;}
        if(window.count()>=maximum)return false;
        windows.put(key,new Window(window.startedAt(),window.count()+1));return true;
    }

    private void prune(long now){
        if(windows.size()<5000)return;
        Iterator<Map.Entry<String,Window>> iterator=windows.entrySet().iterator();
        while(iterator.hasNext()){Map.Entry<String,Window> item=iterator.next();if(now-item.getValue().startedAt()>=WINDOW_MS||windows.size()>4000)iterator.remove();}
    }

    private Limit limit(String method,String path){
        if("POST".equals(method)&&("/api/auth/login".equals(path)||"/api/auth/register".equals(path)))return new Limit("auth",12);
        if("POST".equals(method)&&path.matches("/api/storefront/[^/]+/orders/[^/]+/mpesa"))return new Limit("store-mpesa",5);
        if("POST".equals(method)&&"/api/payments/pesapal/pos-notification".equals(path))return new Limit("pesapal-pos",60);
        if("GET".equals(method)&&"/api/payments/pesapal/subscription-ipn".equals(path))return new Limit("pesapal-subscription-ipn",120);
        if("GET".equals(method)&&"/api/payments/pesapal/storefront-ipn".equals(path))return new Limit("pesapal-storefront-ipn",120);
        if("POST".equals(method)&&path.matches("/api/storefront/[^/]+/orders/[^/]+/pesapal"))return new Limit("pesapal-storefront",5);
        if("POST".equals(method)&&path.matches("/api/storefront/[^/]+/ai-recommendations"))return new Limit("store-ai",8);
        if("POST".equals(method)&&"/api/customer/assistant/compare".equals(path))return new Limit("customer-assistant",8);
        if("POST".equals(method)&&"/api/customer/assistant/order-drafts".equals(path))return new Limit("customer-order-draft",5);
        if("POST".equals(method)&&path.matches("/api/customer/assistant/order-drafts/[^/]+/approve"))return new Limit("customer-order-approve",10);
        if("POST".equals(method)&&path.matches("/api/storefront/[^/]+/orders"))return new Limit("store-order",10);
        if("GET".equals(method)&&path.matches("/api/storefront/[^/]+/orders/[^/]+"))return new Limit("store-track",30);
        if("GET".equals(method)&&path.matches("/api/storefront/[^/]+"))return new Limit("store-catalog",90);
        if("GET".equals(method)&&path.matches("/api/sites/[^/]+/[^/]+"))return new Limit("published-site",90);
        if("POST".equals(method)&&path.matches("/api/sites/[^/]+/[^/]+/contact"))return new Limit("site-contact",5);
        if("POST".equals(method)&&path.matches("/api/sites/[^/]+/[^/]+/chat"))return new Limit("site-chat-start",5);
        if("POST".equals(method)&&path.matches("/api/storefront/[^/]+/chat"))return new Limit("store-chat-start",5);
        if("POST".equals(method)&&path.matches("/api/sites/chat/[^/]+/messages"))return new Limit("site-chat-message",12);
        if("GET".equals(method)&&path.matches("/api/sites/chat/[^/]+"))return new Limit("site-chat-poll",90);
        return null;
    }
    private record Limit(String name,int max){}
    private record Window(long startedAt,int count){}
}
