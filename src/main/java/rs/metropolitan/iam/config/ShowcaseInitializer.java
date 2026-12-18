package rs.metropolitan.iam.config;

import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Synthetic fixture import, never a business API. Only an empty, separate showcase database. */
@Component
@Profile("dev & !prod & !test")
@ConditionalOnProperty(name = "iam.showcase.enabled", havingValue = "true")
public class ShowcaseInitializer implements ApplicationRunner {
    private static final String MARKER = "SE201_SYNTHETIC_SHOWCASE_V1";
    private final JdbcTemplate jdbc;
    private final PasswordEncoder encoder;
    private final Environment environment;
    public ShowcaseInitializer(JdbcTemplate jdbc, PasswordEncoder encoder, Environment environment) {
        this.jdbc=jdbc; this.encoder=encoder; this.environment=environment;
    }
    @Override @Transactional
    public void run(ApplicationArguments args) {
        if (!"iam_showcase".equals(jdbc.queryForObject("select current_database()", String.class)))
            throw new IllegalStateException("Showcase requires a separate iam_showcase database");
        jdbc.execute("select pg_advisory_xact_lock(201, 1)");
        jdbc.execute("select pg_advisory_xact_lock(201, 2)");
        if (Boolean.TRUE.equals(jdbc.queryForObject("select exists(select 1 from audit_logs where details=?)", Boolean.class, MARKER))) return;
        for (String table : List.of("users","roles","resources","access_requests","access_grants","audit_logs","user_roles"))
            if (jdbc.queryForObject("select count(*) from " + table, Long.class) != 0)
                throw new IllegalStateException("Showcase requires empty tables; existing accounts and data will not be modified");
        String password=environment.getProperty("IAM_DEMO_PASSWORD");
        if (password==null || password.isBlank() || password.length()<12 || password.getBytes(StandardCharsets.UTF_8).length>72)
            throw new IllegalStateException("IAM_DEMO_PASSWORD must contain 12 characters and at most 72 UTF-8 bytes");
        Map<String,Long> roles=new LinkedHashMap<>();
        for (String role : List.of("EMPLOYEE","MANAGER","IAM_ADMIN","IT_SECURITY","AUDITOR"))
            roles.put(role, jdbc.queryForObject("insert into roles(name) values (?) returning id",Long.class,role));
        String[] names={"bojan","stefan","nikola","filip","milan","ana","jelena","marko","ivana","petar","marija","luka","tamara","dusan","sara"};
        String[] assigned={"MANAGER","EMPLOYEE","IAM_ADMIN","IT_SECURITY","AUDITOR","MANAGER","EMPLOYEE","EMPLOYEE","EMPLOYEE","EMPLOYEE","EMPLOYEE","EMPLOYEE","EMPLOYEE","EMPLOYEE","EMPLOYEE"};
        Map<String,Long> users=new LinkedHashMap<>();
        Instant base=LocalDate.now(ZoneOffset.UTC).minusDays(29).atTime(8,0).toInstant(ZoneOffset.UTC);
        for (int i=0;i<names.length;i++) {
            String name=names[i];
            Long manager=i==0?null:users.get(i>5?"ana":"bojan");
            long id=jdbc.queryForObject("insert into users(username,email,full_name,password_hash,security_version,status,manager_id) values (?,?,?,?,0,'ACTIVE',?) returning id",Long.class,
                name,name+"@demo.example.test",Character.toUpperCase(name.charAt(0))+name.substring(1)+" (demo)",encoder.encode(password),manager);
            users.put(name,id);
            jdbc.update("insert into user_roles(user_id,role_id) values (?,?)",id,roles.get(assigned[i]));
        }
        long admin=users.get("nikola");
        for (long user:users.values()) audit(admin,"USER_CREATED","USER",user,base,user==admin?MARKER:"Sintetički demonstracioni nalog");
        String[] resourceNames={"Active Directory – VPN Access","SAP – Finance Reporting","CyberArk – Privileged Access","Microsoft 365 – SharePoint","Service Desk – Operator Access","Active Directory – Shared Folder","SAP – Procurement","Microsoft Power BI – Reporting","Exchange – Shared Mailbox","HR Portal – Employee Management"};
        List<Long> resources=new ArrayList<>();
        for (int i=0;i<resourceNames.length;i++) {
            long id=jdbc.queryForObject("insert into resources(code,name,description,active) values (?,?,?,true) returning id",Long.class,
                "SHOWCASE_"+(i+1),resourceNames[i],"Sintetički demonstracioni resurs; bez spoljne integracije.");
            resources.add(id); audit(admin,"RESOURCE_CREATED","RESOURCE",id,base,"Sintetički demonstracioni resurs");
        }
        // Every requester/resource pair is unique. Stefan retains resources 4-10 for live demonstration.
        String[] requesters={"stefan","jelena","marko","ivana","petar","marija","luka","tamara","dusan","sara"};
        for (int i=0;i<30;i++) {
            long owner=users.get(requesters[i%10]);
            long manager=users.get(i%10==0?"bojan":"ana");
            String status=i<12?"COMPLETED":i<18?"SUBMITTED":i<23?"APPROVED":i<27?"REJECTED":"REVOKED";
            Instant submitted=base.plus(Duration.ofDays(i)).plusSeconds(3600);
            boolean decided=Set.of("COMPLETED","APPROVED","REJECTED").contains(status);
            String note=decided?(status.equals("REJECTED")?"Sintetički primer: pristup nije potreban za opisani zadatak.":"Sintetički primer: poslovna potreba je potvrđena."):null;
            long request=jdbc.queryForObject("insert into access_requests(version,requester_id,resource_id,justification,status,submitted_at,decided_by_id,decided_at,decision_note,revoked_at) values (0,?,?,?,?,?,?,?,?,?) returning id",Long.class,
                owner,resources.get(i/10),"Sintetički primer "+(i+1)+": pristup je potreban za demonstraciju poslovnog zadatka.",status,Timestamp.from(submitted),decided?manager:null,
                decided?Timestamp.from(submitted.plusSeconds(600)):null,note,status.equals("REVOKED")?Timestamp.from(submitted.plusSeconds(900)):null);
            audit(owner,"REQUEST_SUBMITTED","ACCESS_REQUEST",request,submitted,"Sintetički demonstracioni događaj");
            if (decided) audit(manager,status.equals("REJECTED")?"REQUEST_REJECTED":"REQUEST_APPROVED","ACCESS_REQUEST",request,submitted.plusSeconds(600),"Sintetički demonstracioni događaj");
            if (status.equals("REVOKED")) audit(owner,"REQUEST_REVOKED","ACCESS_REQUEST",request,submitted.plusSeconds(900),"Sintetički demonstracioni događaj");
            if (status.equals("COMPLETED")) {
                jdbc.update("insert into access_grants(request_id,granted_by_id,granted_at) values (?,?,?)",request,admin,Timestamp.from(submitted.plusSeconds(1200)));
                audit(admin,"ACCESS_GRANTED","ACCESS_REQUEST",request,submitted.plusSeconds(1200),"Sintetički demonstracioni događaj");
            }
        }
    }
    private void audit(long actor,String action,String type,long subject,Instant time,String details) {
        jdbc.update("insert into audit_logs(actor_id,action,subject_type,subject_id,occurred_at,details) values (?,?,?,?,?,?)",actor,action,type,subject,Timestamp.from(time),details);
    }
}
