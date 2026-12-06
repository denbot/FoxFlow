package bot.den.foxflow.builders.classes;

import bot.den.foxflow.Field;
import bot.den.foxflow.Generated;
import bot.den.foxflow.builders.HasClassName;
import bot.den.foxflow.builders.names.Names;
import bot.den.foxflow.builders.TypedBuilder;
import bot.den.foxflow.builders.features.CommandsV2;
import bot.den.foxflow.builders.methods.TransitionToBuilder;
import bot.den.foxflow.builders.methods.TransitionToBuilder.TransitionToCode;
import bot.den.foxflow.validator.RecordValidator;
import com.palantir.javapoet.*;

import javax.lang.model.element.Modifier;
import java.util.List;

public class LimitedToBuilder implements TypedBuilder<TypeSpec>, HasClassName {
    private final TypeSpec.Builder builder;
    private final Names names;

    public LimitedToBuilder(
            Names names
    ) {
        this.names = names;
        builder = TypeSpec.classBuilder(names.dsl().limitedToName())
                .addModifiers(Modifier.PUBLIC)
                .addAnnotation(Generated.class);

        addFields();
        addConstructor();
        addRunMethod();
        addFailLoudlyMethod();
        addTransitionToMethods();
    }

    private void addFields() {
        builder.addField(FieldSpec
                .builder(names.internals().managerName(), "manager")
                .addModifiers(Modifier.FINAL)
                .build()
        );

        builder.addField(FieldSpec
                .builder(names.dataTypeName(), "fromState")
                .addModifiers(Modifier.FINAL)
                .build()
        );

        builder.addField(FieldSpec
                .builder(names.dataTypeName(), "toState")
                .addModifiers(Modifier.FINAL)
                .build()
        );
    }

    private void addConstructor() {
        MethodSpec.Builder constructorBuilder = MethodSpec
                .constructorBuilder()
                .addModifiers(Modifier.PUBLIC)
                .addParameter(names.internals().managerName(), "manager")
                .addParameter(names.dataTypeName(), "fromState")
                .addParameter(names.dataTypeName(), "toState")
                .addCode("""
                        this.manager = manager;
                        this.fromState = fromState;
                        this.toState = toState;
                        """);

        if (names.validator().supportsStateTransition()) {
            constructorBuilder.addStatement("fromState.attemptTransitionTo(toState)");
        }

        builder.addMethod(constructorBuilder.build());
    }

    private void addRunMethod() {
        builder.addMethod(MethodSpec
                .methodBuilder("run")
                .addModifiers(Modifier.PUBLIC)
                .addParameter(this.names.features().commandType(), "command")
                .addCode("""
                        var rule = new $1T(new $2T(toState), new $3T(command));
                        this.manager.addRule(fromState, rule);
                        """,
                        names.rule().name(),
                        names.rule().condition().onTransition(),
                        names.rule().action().runCommand())
                .build()
        );
    }

    private void addFailLoudlyMethod() {
        builder.addMethod(MethodSpec
                .methodBuilder("failLoudly")
                .addModifiers(Modifier.PUBLIC)
                .addCode("""
                        var rule = new $1T(new $2T(toState), new $3T());
                        this.manager.addRule(fromState, rule);
                        """,
                        names.rule().name(),
                        names.rule().condition().onTransition(),
                        names.rule().action().failLoudly())
                .build()
        );
    }

    private void addTransitionToMethods() {
        var transitionToBuilder = new TransitionToBuilder(names, new TransitionToCode() {
            @Override
            public CodeBlock enumCode() {
                if(LimitedToBuilder.this.names.features().commandsV2() instanceof CommandsV2 commandsV2) {
                    return CodeBlock.of("this.run($1T.runOnce(() -> this.manager.updateState(state)).ignoringDisable(true));", commandsV2.commands());
                }
                return CodeBlock.of("this.run(() -> this.manager.updateState(state));");
            }

            @Override
            public CodeBlock internalData() {
                if(LimitedToBuilder.this.names.features().commandsV2() instanceof CommandsV2 commandsV2) {
                    return CodeBlock.of("this.run($1T.runOnce(() -> this.manager.updateState(state)).ignoringDisable(true));", commandsV2.commands());
                }
                return CodeBlock.of("this.run(() -> this.manager.updateState(state));");
            }

            @Override
            public CodeBlock fields(RecordValidator recordValidator, List<Field<ClassName>> fields) {
                return CodeBlock
                        .builder()
                        .add("transitionTo(")
                        .add(
                                recordValidator.dataEmitter(fields)
                                        .withConstructor()
                                        .withNestedClassesWrapped()
                                        .emit()
                        )
                        .add(");")
                        .build();
            }

            @Override
            public TypeName returnType() {
                return TypeName.VOID;
            }
        });

        for (var method : transitionToBuilder.build()) {
            builder.addMethod(method);
        }
    }

    @Override
    public TypeSpec build() {
        return builder.build();
    }

    @Override
    public ClassName className() {
        return names.dsl().limitedToName();
    }
}
