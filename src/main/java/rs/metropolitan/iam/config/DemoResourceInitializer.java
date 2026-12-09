package rs.metropolitan.iam.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import rs.metropolitan.iam.resource.model.ITResource;
import rs.metropolitan.iam.resource.repository.ITResourceRepository;

@Component
@Profile("dev & !prod & !test")
@ConditionalOnProperty(name = "iam.demo.enabled", havingValue = "true")
public class DemoResourceInitializer implements ApplicationRunner {
    private final ITResourceRepository resources;
    public DemoResourceInitializer(ITResourceRepository resources) { this.resources = resources; }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        add("DEMO_AD_VPN", "Active Directory – VPN Access");
        add("DEMO_SAP_FINANCE", "SAP – Finance Reporting");
        add("DEMO_CYBERARK", "CyberArk – Privileged Access");
        add("DEMO_M365_SHAREPOINT", "Microsoft 365 – SharePoint Access");
        add("DEMO_SERVICE_DESK", "Service Desk – Operator Access");
    }

    private void add(String code, String name) {
        if (resources.findByCode(code).isEmpty()) {
            resources.save(new ITResource(code, name, "Simulirani resurs za demonstraciju; bez spoljne integracije."));
        }
    }
}
