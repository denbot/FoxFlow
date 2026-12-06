package bot.den.foxflow.builders.names;

import com.palantir.javapoet.ClassName;

public record Internals(
        ClassName managerName,
        ClassName transitionQueueName,
        ClassName pairName,
        ClassName timeName,
        ClassName runtimeCacheName,
        ClassName enabledCacheName
) {
    public Internals(ClassName stateMachineName, String obfuscatedPackageName) {
        ClassName transitionQueueName = ClassName.get(obfuscatedPackageName, "TransitionQueue");

        this(
                stateMachineName.nestedClass("Manager"),
                transitionQueueName,
                transitionQueueName.peerClass("Pair"),
                transitionQueueName.peerClass("Time"),
                transitionQueueName.peerClass("RuntimeCache"),
                transitionQueueName.peerClass("EnabledCache")
        );
    }
}
