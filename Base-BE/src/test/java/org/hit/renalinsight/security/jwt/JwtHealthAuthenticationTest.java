package org.hit.renalinsight.security.jwt;

import org.hit.renalinsight.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.*;
import org.springframework.security.core.context.SecurityContextHolder;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JwtHealthAuthenticationTest {
    @Test void configuredAdminCanProbeDatabaseFailureWithoutRepositoryAccess() throws Exception {
        var jwt=mock(JwtService.class);var users=mock(UserRepository.class);
        when(jwt.verify("signed")).thenReturn(new JwtService.Claims(42L,"admin@renal.local","ADMIN"));
        var filter=new JwtAuthenticationFilter(jwt,users,"admin@renal.local");
        var request=new MockHttpServletRequest("GET","/api/admin/health");request.addHeader("Authorization","Bearer signed");
        try {
            filter.doFilter(request,new MockHttpServletResponse(),(req,res)->{
                var auth=SecurityContextHolder.getContext().getAuthentication();
                assertNotNull(auth);assertEquals(42L,auth.getPrincipal());
                assertTrue(auth.getAuthorities().stream().anyMatch(value->value.getAuthority().equals("ROLE_ADMIN")));
            });
            verifyNoInteractions(users);
        } finally {SecurityContextHolder.clearContext();}
    }
    @Test void ordinaryEndpointsStillRequireCurrentDatabaseAccount() throws Exception {
        var jwt=mock(JwtService.class);var users=mock(UserRepository.class);
        when(jwt.verify("signed")).thenReturn(new JwtService.Claims(42L,"admin@renal.local","ADMIN"));
        when(users.findById(42L)).thenReturn(java.util.Optional.empty());
        var request=new MockHttpServletRequest("GET","/api/admin/stats");request.addHeader("Authorization","Bearer signed");
        try {
            new JwtAuthenticationFilter(jwt,users,"admin@renal.local").doFilter(request,new MockHttpServletResponse(),
                (req,res)->assertNull(SecurityContextHolder.getContext().getAuthentication()));
            verify(users).findById(42L);
        } finally {SecurityContextHolder.clearContext();}
    }
}
