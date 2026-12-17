package org.hit.renalinsight;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import static org.junit.jupiter.api.Assertions.*;

class ClinicalMigrationTest {
    @Test void upgradesExistingUserAndPredictionWithoutDeletingThem() {
        var datasource=new DriverManagerDataSource("jdbc:h2:mem:migrationupgrade;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1","sa","");
        Flyway.configure().dataSource(datasource).target("1").load().migrate();
        var jdbc=new JdbcTemplate(datasource);
        jdbc.update("insert into app_user(id,email,password_hash,full_name,role,created_at) values(100,'old@example.test','hash','Existing user','USER',CURRENT_TIMESTAMP)");
        jdbc.update("insert into prediction(user_id,patient_code,age,bp,htn,dm,cad,appet,pe,ane,sg,al,su,rbc,pc,pcc,ba,bgr,bu,sc,sod,pot,hemo,pcv,wc,rc,status,outcome,risk_score,model_version,created_at) values(100,'OLD_001',54,90,'yes','no','no','good','no','no',1.015,1,0,'normal','normal','notpresent','notpresent',100,45,1.2,135,4.2,13,40,8000,4.5,'COMPLETED','NORMAL',0.2,'old-v1',CURRENT_TIMESTAMP)");
        Flyway.configure().dataSource(datasource).load().migrate();
        assertEquals(1,jdbc.queryForObject("select count(*) from prediction",Integer.class));
        assertEquals("PATIENT",jdbc.queryForObject("select user_type from app_user where id=100",String.class));
        assertEquals(1,jdbc.queryForObject("select count(*) from prediction p join patient_record r on r.id=p.patient_id where r.owner_id=100 and r.self_assessment=true",Integer.class));
        assertEquals("OLD_001",jdbc.queryForObject("select patient_code from prediction",String.class));
    }
}
