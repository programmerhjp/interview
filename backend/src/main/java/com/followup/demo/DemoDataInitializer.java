package com.followup.demo;

import com.followup.iam.StaffUserMapper;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("demo")
public class DemoDataInitializer implements ApplicationRunner {

    private final StaffUserMapper staffUserMapper;
    private final DemoSeedService demoSeedService;

    public DemoDataInitializer(StaffUserMapper staffUserMapper, DemoSeedService demoSeedService) {
        this.staffUserMapper = staffUserMapper;
        this.demoSeedService = demoSeedService;
    }

    @Override
    public void run(ApplicationArguments args) {
        Long staffCount = staffUserMapper.selectCount(null);
        if (staffCount == null || staffCount == 0) {
            demoSeedService.reset();
        }
    }
}
