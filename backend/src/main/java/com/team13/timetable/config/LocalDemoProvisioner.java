package com.team13.timetable.config;

import com.team13.timetable.e1.model.AllocationItem;
import com.team13.timetable.e1.service.AllocationVersionService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Opt-in local demo records only; all are clearly synthetic pilot examples. */
@Component
@Profile("!test")
@Order(2)
public class LocalDemoProvisioner implements ApplicationRunner {
    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwords;
    private final AllocationVersionService allocations;
    private final String adminName;
    private final String password;
    private final boolean enabled;

    public LocalDemoProvisioner(JdbcTemplate jdbc, PasswordEncoder passwords, AllocationVersionService allocations,
            @Value("${local.bootstrap-admin-username:admin}") String adminName,
            @Value("${local.demo-password:}") String password,
            @Value("${local.demo-data-enabled:false}") boolean enabled) {
        this.jdbc=jdbc; this.passwords=passwords; this.allocations=allocations;
        this.adminName=adminName; this.password=password; this.enabled=enabled;
    }

    @Override @Transactional
    public void run(ApplicationArguments args) {
        if (!enabled || password.isBlank()) return;
        Long department=jdbc.queryForObject("SELECT id FROM department WHERE department_code='CSE'",Long.class);
        if (department==null || !jdbc.queryForObject("SELECT COUNT(*) FROM app_user WHERE department_id=? AND username=?",Integer.class,department,adminName).equals(1)) return;
        if (jdbc.queryForObject("SELECT COUNT(*) FROM semester_term WHERE department_id=? AND term_code='LOCAL-DEMO-2026S1'",Integer.class,department)>0) return;
        long admin=jdbc.queryForObject("SELECT id FROM app_user WHERE department_id=? AND username=?",Long.class,department,adminName);
        jdbc.update("INSERT INTO semester_term(department_id,term_code,academic_year,semester_no) VALUES (?,'LOCAL-DEMO-2026S1','2026-27',1)",department);
        long term=jdbc.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
        for(int y=1;y<=4;y++) jdbc.update("INSERT INTO term_year_config(term_id,year_no,working_days_per_week,periods_per_day,generation_timeout_seconds) VALUES (?,?,5,7,300)",term,y);
        String[] users={"fy-coordinator","all-coordinator","faculty-demo"};
        String[] roles={"COORDINATOR","COORDINATOR","FACULTY"};
        for(int i=0;i<users.length;i++) {
            jdbc.update("INSERT INTO app_user(department_id,username,password_hash,user_role,coordinator_subtype) VALUES (?,?,?, ?,?)",department,users[i],passwords.encode(password),roles[i],i==0?"FIRST_YEAR":i==1?"ALL_YEAR":null);
        }
        long facultyUser=jdbc.queryForObject("SELECT id FROM app_user WHERE department_id=? AND username='faculty-demo'",Long.class,department);
        int[] subjectCounts={8,8,7,7};
        int subjectSerial=1;
        long[] divisions=new long[5]; long[] subjectsForAllocation=new long[5];
        for(int year=1;year<=4;year++) {
            jdbc.update("INSERT INTO division(department_id,year_no,division_code,strength) VALUES (?,?,'A',40)",department,year);
            divisions[year]=jdbc.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
            for(int n=1;n<=subjectCounts[year-1];n++) {
                String code=String.format("PILOT-Y%d-%02d",year,n);
                jdbc.update("INSERT INTO subject(department_id,subject_code,name,year_no,subject_type) VALUES (?,?,?,?,'THEORY')",department,code,"Pilot subject "+subjectSerial,year);
                long id=jdbc.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
                if(n==1) subjectsForAllocation[year]=id;
                subjectSerial++;
            }
        }
        String[] facultyNames={"Pilot Faculty One","Pilot Faculty Two","Pilot Faculty Three","Pilot Faculty Four"};
        long[] facultyIds=new long[4];
        for(int i=0;i<8;i++) {
            boolean lab=i>=5;
            jdbc.update("INSERT INTO room(department_id,room_code,name,room_type,capacity) VALUES (?,?,?,?,?)",department,"PILOT-R"+(i+1),"Pilot room "+(i+1),lab?"LAB":"CLASSROOM",lab?40:60);
        }
        for(int i=0;i<4;i++) {
            jdbc.update("INSERT INTO faculty(department_id,user_id,faculty_code,display_name) VALUES (?,?,?,?)",department,i==0?facultyUser:null,"PILOT-F"+(i+1),facultyNames[i]);
            facultyIds[i]=jdbc.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
            jdbc.update("INSERT INTO faculty_term_config(faculty_id,term_id,max_weekly_hours) VALUES (?,?,20)",facultyIds[i],term);
        }
        for(int year=1;year<=4;year++) {
            jdbc.update("INSERT INTO faculty_subject_eligibility(faculty_id,subject_id) VALUES (?,?)",facultyIds[year-1],subjectsForAllocation[year]);
            allocations.addAssignment(term,year,admin,new AllocationItem(divisions[year],subjectsForAllocation[year],3));
        }
    }
}
