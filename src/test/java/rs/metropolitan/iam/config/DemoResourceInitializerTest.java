package rs.metropolitan.iam.config;

import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import rs.metropolitan.iam.resource.model.ITResource;
import rs.metropolitan.iam.resource.repository.ITResourceRepository;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class DemoResourceInitializerTest {
    @Test
    void createsFiveResourcesAndDoesNotOverwriteExistingOnes() {
        Map<String, ITResource> stored = new HashMap<>();
        ITResourceRepository repository = mock(ITResourceRepository.class);
        when(repository.findByCode(anyString())).thenAnswer(call -> Optional.ofNullable(stored.get(call.getArgument(0))));
        when(repository.save(any(ITResource.class))).thenAnswer(call -> {
            ITResource resource = call.getArgument(0); stored.put(resource.getCode(), resource); return resource;
        });
        var initializer = new DemoResourceInitializer(repository);
        initializer.run(new DefaultApplicationArguments());
        assertEquals(5, stored.size());
        assertEquals(Set.of("Active Directory – VPN Access", "SAP – Finance Reporting", "CyberArk – Privileged Access",
            "Microsoft 365 – SharePoint Access", "Service Desk – Operator Access"),
            stored.values().stream().map(ITResource::getName).collect(java.util.stream.Collectors.toSet()));
        stored.get("DEMO_AD_VPN").deactivate();
        initializer.run(new DefaultApplicationArguments());
        assertFalse(stored.get("DEMO_AD_VPN").isActive());
        verify(repository, times(5)).save(any());
    }

    @Test
    void demoResourcesRequireDevOptInAndAreDisabledInTestsAndProduction() {
        var runner = new ApplicationContextRunner()
            .withPropertyValues("spring.profiles.active=isolated", "iam.demo.enabled=false")
            .withUserConfiguration(DemoResourceInitializer.class)
            .withBean(ITResourceRepository.class, () -> mock(ITResourceRepository.class));
        runner.run(context -> assertTrue(context.getBeansOfType(DemoResourceInitializer.class).isEmpty()));
        runner.withPropertyValues("iam.demo.enabled=true")
            .run(context -> assertTrue(context.getBeansOfType(DemoResourceInitializer.class).isEmpty()));
        runner.withInitializer(context -> context.getEnvironment().setActiveProfiles("dev"))
            .withPropertyValues("iam.demo.enabled=true")
            .run(context -> assertNotNull(context.getBean(DemoResourceInitializer.class)));
        for (String profile : new String[]{"test", "prod"}) {
            runner.withInitializer(context -> context.getEnvironment().setActiveProfiles("dev", profile))
                .withPropertyValues("iam.demo.enabled=true")
                .run(context -> assertTrue(context.getBeansOfType(DemoResourceInitializer.class).isEmpty()));
        }
    }
}
