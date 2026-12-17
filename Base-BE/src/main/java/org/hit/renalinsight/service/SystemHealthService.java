package org.hit.renalinsight.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.*;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

@Service
public class SystemHealthService implements AutoCloseable {
    private final DataSource datasource;
    private final Clock clock;
    private final RestTemplate client;
    private final String aiUrl;
    private final long timeoutMs;
    private final ExecutorService probes=new ThreadPoolExecutor(2,2,0,TimeUnit.MILLISECONDS,
        new SynchronousQueue<>(),task->{Thread thread=new Thread(task,"system-health-probe");thread.setDaemon(true);return thread;},
        new ThreadPoolExecutor.AbortPolicy());
    public SystemHealthService(DataSource datasource,Clock clock,RestTemplateBuilder builder,
        @Value("${application.ai.base-url:}") String aiUrl,
        @Value("${application.health.timeout-ms:3000}") long timeoutMs) {
        this.datasource=datasource;this.clock=clock;this.aiUrl=aiUrl.replaceAll("/+$","");
        this.timeoutMs=Math.max(100,Math.min(timeoutMs,10000));
        this.client=builder.setConnectTimeout(Duration.ofMillis(this.timeoutMs)).setReadTimeout(Duration.ofMillis(this.timeoutMs)).build();
    }
    public record ComponentHealth(String status,long responseTimeMs,String modelVersion,String detail) {}
    public record SystemHealth(String status,Instant checkedAt,long responseTimeMs,Map<String,ComponentHealth> components) {}
    public SystemHealth check() {
        long start=System.nanoTime();var checkedAt=clock.instant();
        var db=submit(this::database);var ai=submit(this::ai);
        long deadline=start+TimeUnit.MILLISECONDS.toNanos(timeoutMs);
        var dbResult=await(db,deadline);var aiResult=await(ai,deadline);
        String overall="DOWN".equals(dbResult.status())?"DOWN":"UP".equals(aiResult.status())?"UP":"DEGRADED";
        return new SystemHealth(overall,checkedAt,elapsed(start),Map.of(
            "backend",new ComponentHealth("UP",0,null,null),"database",dbResult,"ai",aiResult));
    }
    private Future<ComponentHealth> submit(Callable<ComponentHealth> work) {
        try {return probes.submit(work);} catch(RejectedExecutionException ex) {return CompletableFuture.completedFuture(new ComponentHealth("DOWN",0,null,"Health checks are busy; retry shortly"));}
    }
    private ComponentHealth await(Future<ComponentHealth> result,long deadline) {
        try {
            if(result.isDone()) return result.get();
            return result.get(Math.max(1,deadline-System.nanoTime()),TimeUnit.NANOSECONDS);
        } catch(InterruptedException ex) {Thread.currentThread().interrupt();result.cancel(true);return new ComponentHealth("DOWN",timeoutMs,null,"Check interrupted");}
        catch(Exception ex) {result.cancel(true);return new ComponentHealth("DOWN",timeoutMs,null,"Health check timed out or failed");}
    }
    private ComponentHealth database() {
        long start=System.nanoTime();
        try(var connection=datasource.getConnection();var statement=connection.createStatement()) {
            statement.setQueryTimeout((int)Math.max(1,(timeoutMs+999)/1000));
            try(var rows=statement.executeQuery("SELECT 1")) {
                if(!rows.next() || rows.getInt(1)!=1) throw new IllegalStateException();
            }
            return new ComponentHealth("UP",elapsed(start),null,null);
        } catch(Exception ex) {return new ComponentHealth("DOWN",elapsed(start),null,"Database is unavailable");}
    }
    private ComponentHealth ai() {
        long start=System.nanoTime();
        if(aiUrl.isBlank()) return new ComponentHealth("DOWN",elapsed(start),null,"AI_API_URL is not configured");
        try {
            var body=client.getForObject(aiUrl+"/health",Map.class);
            if(body==null || !"UP".equals(body.get("status"))) return new ComponentHealth("DOWN",elapsed(start),null,"AI did not confirm readiness");
            Object version=body.get("modelVersion");
            return new ComponentHealth("UP",elapsed(start),version instanceof String?(String)version:null,null);
        } catch(Exception ex) {return new ComponentHealth("DOWN",elapsed(start),null,"AI health endpoint is unavailable or model is not loaded");}
    }
    private static long elapsed(long start) {return TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start);}
    @jakarta.annotation.PreDestroy public void close() {probes.shutdownNow();}
}
