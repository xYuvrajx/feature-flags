package com.featureflags.server.sdk;

import com.featureflags.server.flag.Flag;
import com.featureflags.server.flag.FlagConfig;
import com.featureflags.server.flag.FlagRepository;
import com.featureflags.server.project.Environment;
import com.featureflags.server.sdk.SdkDto.SdkFlagResponse;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class SnapshotService {

    private final FlagRepository flags;

    public SnapshotService(FlagRepository flags) {
        this.flags = flags;
    }

    public List<SdkFlagResponse> load(Long projectId, Environment environment) {
        List<SdkFlagResponse> snapshot = new ArrayList<>();

        for (Flag flag : flags.findByProjectIdOrderByKey(projectId)) {
            FlagConfig config = flag.getConfigs().get(environment);
            snapshot.add(new SdkFlagResponse(flag.getKey(), config.isEnabled(), config.getRules()));
        }

        return snapshot;
    }
}
