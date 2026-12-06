package bot.den.foxflow.builders.classes;

import bot.den.foxflow.Generated;
import bot.den.foxflow.builders.FieldHelper;
import bot.den.foxflow.builders.HasClassName;
import bot.den.foxflow.builders.names.Names;
import bot.den.foxflow.builders.TypedBuilder;
import bot.den.foxflow.builders.features.CommandsV2;
import bot.den.foxflow.validator.RecordValidator;
import com.palantir.javapoet.*;
import org.wpilib.event.EventLoop;

import javax.lang.model.element.Modifier;

public class FromBuilder implements TypedBuilder<TypeSpec>, HasClassName {
    private final TypeSpec.Builder builder;
    private final Names names;

    public FromBuilder(
            Names names
    ) {
        this.names = names;
        builder = TypeSpec.classBuilder(names.dsl().fromName())
                .addModifiers(Modifier.PUBLIC)
                .addAnnotation(Generated.class);

        addFields();
        addConstructor();
        addToMethods();
        addTriggerMethods();
        addGatesCommandMethod();
    }

    private void addFields() {
        builder.addField(FieldSpec
                .builder(names.internals().managerName(), "manager")
                .addModifiers(Modifier.PRIVATE, Modifier.FINAL)
                .build()
        );

        builder.addField(FieldSpec
                .builder(names.dataTypeName(), "targetState")
                .addModifiers(Modifier.PRIVATE, Modifier.FINAL)
                .build()
        );
    }

    private void addConstructor() {
        builder.addMethod(MethodSpec
                .constructorBuilder()
                .addModifiers(Modifier.PUBLIC)
                .addParameter(names.internals().managerName(), "manager")
                .addParameter(names.dataTypeName(), "state")
                .addStatement("this.targetState = state")
                .addStatement("this.manager = manager")
                .build()
        );
    }

    private void addToMethods() {
        var validator = names.validator();

        FieldHelper<MethodSpec> toMethods = validator.newFieldHelper();
        toMethods.userDataType(() -> {
            if (validator instanceof RecordValidator) {
                // Inside the method doesn't call this, and we don't want the user to be able to in order to avoid RobotState issues
                return null;
            }

            return MethodSpec
                    .methodBuilder("to")
                    .addModifiers(Modifier.PUBLIC)
                    .addParameter(validator.originalTypeName(), "state")
                    .returns(names.dsl().toName())
                    .addStatement("return new $T(this.manager, this.targetState, state)", names.dsl().toName())
                    .build();
        });

        toMethods.permuteFields(FieldHelper.optional)
                .fields((fields, className) -> {
                    if (!(validator instanceof RecordValidator rv)) {
                        throw new UnsupportedOperationException("This method should not have been called with a non-record validator");
                    }

                    // Can't go to an empty list
                    if (className == null) {
                        return null;
                    }

                    boolean hasRobotStateField = fields.stream().anyMatch(f -> f.value().equals(names.robotStateName()));
                    var returnValue = hasRobotStateField ? names.dsl().limitedToName() : names.dsl().toName();
                    var callingMethodName = returnValue.equals(names.dsl().toName()) ? "to" : "limitedTo";

                    MethodSpec.Builder methodBuilder = MethodSpec
                            .methodBuilder("to")
                            .addModifiers(Modifier.PUBLIC)
                            .returns(returnValue);

                    for (var field : fields) {
                        methodBuilder.addParameter(field.value(), field.name());
                    }

                    CodeBlock code = CodeBlock
                            .builder()
                            .add("return $L(\n", callingMethodName)
                            .add(
                                    rv.dataEmitter(fields)
                                            .withConstructor()
                                            .withNestedClassesWrapped()
                                            .emit()
                            )
                            .add(");\n")
                            .build();

                    return methodBuilder.addCode(code).build();
                });

        // For field sets without a robot state, this internal method will be called
        toMethods.wrappedType(() -> MethodSpec
                .methodBuilder("to")
                .addModifiers(Modifier.PRIVATE)
                .returns(names.dsl().toName())
                .addParameter(validator.wrappedClassName(), "state")
                .addStatement("return new $T(this.manager, this.targetState, state)", names.dsl().toName())
                .build());

        // For field sets with a robot state, this internal method will be called, which returns the LimitedTo class
        if (validator instanceof RecordValidator rv && rv.robotStatePresent) {
            var method = MethodSpec
                    .methodBuilder("limitedTo")
                    .addModifiers(Modifier.PRIVATE)
                    .returns(names.dsl().limitedToName())
                    .addParameter(names.dataTypeName(), "state")
                    .addStatement("return new $T(this.manager, this.targetState, state)", names.dsl().limitedToName())
                    .build();

            toMethods.add(method);
        }

        for (var method : toMethods) {
            builder.addMethod(method);
        }
    }

    private void addTriggerMethods() {
        if (this.names.features().commandsV2() instanceof CommandsV2 commandsV2) {
            builder.addMethod(MethodSpec
                    .methodBuilder("trigger")
                    .addModifiers(Modifier.PUBLIC)
                    .returns(commandsV2.trigger())
                    .addStatement("return this.trigger($T.getInstance().getDefaultButtonLoop())", commandsV2.commandScheduler())
                    .build()
            );

            builder.addMethod(MethodSpec
                    .methodBuilder("trigger")
                    .addModifiers(Modifier.PUBLIC)
                    .returns(commandsV2.trigger())
                    .addParameter(EventLoop.class, "eventLoop")
                    .addStatement("return manager.trigger(eventLoop, targetState)")
                    .build()
            );
        }
    }

    private void addGatesCommandMethod() {
        builder.addMethod(MethodSpec
                .methodBuilder("gatesCommand")
                .addModifiers(Modifier.PUBLIC)
                .addParameter(names.features().commandType(), "command")
                .returns(names.dsl().gatesCommandName())
                .addStatement(
                        "return new $1T(manager.inExpectedState(this.targetState), command)",
                        names.dsl().gatesCommandName()
                )
                .build()
        );
    }

    @Override
    public TypeSpec build() {
        return builder.build();
    }

    @Override
    public ClassName className() {
        return names.dsl().fromName();
    }
}
