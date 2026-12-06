package bot.den.foxflow.builders.names;

import bot.den.foxflow.Environment;
import bot.den.foxflow.RobotState;
import bot.den.foxflow.builders.features.Features;
import bot.den.foxflow.validator.EnumValidator;
import bot.den.foxflow.validator.RecordValidator;
import bot.den.foxflow.validator.Validator;
import com.palantir.javapoet.ClassName;

import javax.lang.model.util.Elements;

public record Names(
        Validator validator,

        // State Machine names
        DSL dsl,
        Internals internals,
        ClassName robotStateName,

        // Sub-names for deeply nested classes
        Rule rule,

        // Support for features
        Features features,

        // Related useful names we might use from features that are easier to propagate up in one place
        ClassName dataTypeName,
        ClassName commandTypeName
) {
    public Names(
            Environment environment,
            Validator validator
    ) {
        ClassName annotatedClassName = (ClassName) ClassName.get(environment.element().asType());

        this(
                environment.processingEnvironment().getElementUtils(),
                validator,
                annotatedClassName.peerClass(annotatedClassName.simpleName() + "StateMachine"),
                environment.getObfuscatedPackageName(annotatedClassName)
        );
    }

    private Names(
            Elements elements,
            Validator validator,
            ClassName stateMachineClassName,
            String obfuscatedPackageName
    ) {
        Features features = new Features(elements);

        ClassName dataTypeName = dataTypeName(validator);
        var dsl = new DSL(stateMachineClassName, obfuscatedPackageName);
        var internals = new Internals(stateMachineClassName, obfuscatedPackageName);
        this(
                validator,
                dsl,
                internals,
                ClassName.get(RobotState.class),
                new Rule(obfuscatedPackageName),
                features,
                dataTypeName,
                features.commandType()
        );
    }

    private static ClassName dataTypeName(Validator validator) {
        if (validator instanceof EnumValidator) {
            return validator.originalTypeName();
        } else if (validator instanceof RecordValidator) {
            return validator.wrappedClassName();
        } else {
            throw new RuntimeException("The StateMachine annotation is only valid on enums and records");
        }
    }
}
