package org.hit.renalinsight.service;

import java.sql.*;
import java.time.*;
import java.util.concurrent.atomic.AtomicReference;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class SystemHealthServiceTest {
    private static final Clock CLOCK=Clock.fixed(Instant.parse("2026-12-17T00:00:00Z"),ZoneOffset.UTC);
    private DataSource database(boolean up) throws Exception {
        var source=mock(DataSource.class);
        if(!up) {when(source.getConnection()).thenThrow(new SQLException("offline"));return source;}
        var connection=mock(Connection.class);var statement=mock(Statement.class);var rows=mock(ResultSet.class);
        when(source.getConnection()).thenReturn(connection);when(connection.createStatement()).thenReturn(statement);
        when(statement.executeQuery("SELECT 1")).thenReturn(rows);when(rows.next()).thenReturn(true);when(rows.getInt(1)).thenReturn(1);
        return source;
    }
    @Test void combinesRealProbeResultsAndOnlyReportsProvidedVersion() throws Exception {
        var server=new AtomicReference<MockRestServiceServer>();
        var builder=new RestTemplateBuilder().additionalCustomizers(client->server.set(MockRestServiceServer.createServer(client)));
        try(var service=new SystemHealthService(database(true),CLOCK,builder,"http://ai.test",3000)) {
            server.get().expect(requestTo("http://ai.test/health")).andRespond(withSuccess("{\"status\":\"UP\",\"modelVersion\":\"model-v1\"}",MediaType.APPLICATION_JSON));
            var result=service.check();assertEquals("UP",result.status());assertEquals(CLOCK.instant(),result.checkedAt());
            assertEquals("model-v1",result.components().get("ai").modelVersion());server.get().verify();
        }
        try(var service=new SystemHealthService(database(true),CLOCK,builder,"http://ai.test",3000)) {
            server.get().expect(requestTo("http://ai.test/health")).andRespond(withSuccess("{\"status\":\"UP\"}",MediaType.APPLICATION_JSON));
            assertNull(service.check().components().get("ai").modelVersion());
        }
    }
    @Test void unavailableAiDegradesAndUnavailableDatabaseTakesPrecedence() throws Exception {
        try(var service=new SystemHealthService(database(true),CLOCK,new RestTemplateBuilder(),"",3000)) {
            var result=service.check();assertEquals("DEGRADED",result.status());assertEquals("UP",result.components().get("database").status());
        }
        try(var service=new SystemHealthService(database(false),CLOCK,new RestTemplateBuilder(),"",3000)) {
            assertEquals("DOWN",service.check().status());
        }
    }
    @Test void boundsTheWaitEvenWhenConnectionAcquisitionStalls() throws Exception {
        var source=mock(DataSource.class);
        when(source.getConnection()).thenAnswer(call->{Thread.sleep(10000);throw new SQLException("offline");});
        try(var service=new SystemHealthService(source,CLOCK,new RestTemplateBuilder(),"",100)) {
            long started=System.nanoTime();var result=service.check();
            assertEquals("DOWN",result.status());assertTrue(Duration.ofNanos(System.nanoTime()-started).toMillis()<1500);
        }
    }
}
