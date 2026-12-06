package bot.den.foxflow.builders.names;

import com.palantir.javapoet.ClassName;

public record DSL(
        ClassName stateMachineName,
        ClassName fromName,
        ClassName limitedToName,
        ClassName toName,
        ClassName gatesCommandName
) {
    public DSL(ClassName stateMachineName, String obfuscatedPackageName) {
        ClassName fromName = ClassName.get(obfuscatedPackageName, "From");

        this(
                stateMachineName,
                fromName,
                fromName.peerClass("LimitedTo"),
                fromName.peerClass("To"),
                stateMachineName.peerClass("GatesCommand")
        );
    }
}
