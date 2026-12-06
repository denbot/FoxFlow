package bot.den.foxflow.builders.classes;

import bot.den.foxflow.Field;
import bot.den.foxflow.builders.HasClassName;
import bot.den.foxflow.builders.TypedBuilder;
import bot.den.foxflow.builders.names.Names;
import bot.den.foxflow.exceptions.InfiniteLoop;
import bot.den.foxflow.exceptions.InvalidStateTransition;
import bot.den.foxflow.validator.EnumValidator;
import bot.den.foxflow.validator.RecordValidator;
import com.palantir.javapoet.*;

import javax.lang.model.element.Modifier;
import java.util.*;
import java.util.function.Consumer;

public class TransitionQueueBuilder implements TypedBuilder<TypeSpec>, HasClassName {
    private final Names names;
    private final TypeSpec.Builder builder;

    private final TypeName consumerType;

    public TransitionQueueBuilder(Names names) {
        this.names = names;

        this.builder = TypeSpec.classBuilder(names.internals().transitionQueueName())
                .addModifiers(Modifier.PUBLIC);

        this.consumerType = ParameterizedTypeName.get(
                ClassName.get(Consumer.class),
                names.dataTypeName()
        );

        addFields();
        addConstructor();
        addProcessMethod();
        addRunQueueMethod();
    }

    private void addFields() {
        var queueType = ParameterizedTypeName.get(ClassName.get(Queue.class), names.dataTypeName());

        this.builder.addField(FieldSpec
                .builder(queueType, "items")
                .addModifiers(Modifier.PRIVATE, Modifier.FINAL)
                .initializer("new $1T<>()", ArrayDeque.class)
                .build()
        );

        var seenType = ParameterizedTypeName.get(ClassName.get(Set.class), names.dataTypeName());

        this.builder.addField(FieldSpec
                .builder(seenType, "seen")
                .addModifiers(Modifier.PRIVATE, Modifier.FINAL)
                .initializer("new $1T<>()", HashSet.class)
                .build()
        );

        this.builder.addField(FieldSpec
                .builder(names.dataTypeName(), "currentData")
                .addModifiers(Modifier.PRIVATE)
                .build()
        );

        this.builder.addField(FieldSpec
                .builder(consumerType, "processor")
                .addModifiers(Modifier.PRIVATE, Modifier.FINAL)
                .build()
        );

        this.builder.addField(FieldSpec
                .builder(boolean.class, "isProcessing")
                .addModifiers(Modifier.PRIVATE)
                .initializer("false")
                .build()
        );
    }

    private void addConstructor() {
        var constructor = MethodSpec.constructorBuilder()
                .addModifiers(Modifier.PUBLIC)
                .addParameter(consumerType, "processor")
                .addParameter(names.dataTypeName(), "currentData")
                .addStatement("this.processor = processor")
                .addStatement("this.currentData = currentData")
                .addStatement("this.seen.add(currentData)")
                .build();

        builder.addMethod(constructor);
    }

    private void addProcessMethod() {
        var method = MethodSpec.methodBuilder("process")
                .addModifiers(Modifier.PUBLIC)
                .addParameter(names.dataTypeName(), "data")
                .addCode("""
                        items.add(data);
                        
                        runQueue();
                        """)
                .build();

        builder.addMethod(method);
    }

    private void addRunQueueMethod() {
        var method = MethodSpec.methodBuilder("runQueue")
                .addModifiers(Modifier.PRIVATE)
                .addCode("""
                        if(isProcessing) return;
                        // Any recursive calls won't make it past this point, so anything after this point is at the top
                        // level of the call stack.

                        isProcessing = true;
                        try {
                            while(!items.isEmpty()) {
                                var data = items.poll();

                                $1L
                            }
                        } finally {
                            isProcessing = false;
                            seen.clear();
                        }
                        """,
                        getTransitionProtection())
                .build();

        builder.addMethod(method);
    }

    private CodeBlock getTransitionProtection() {
        var validator = names.validator();

        CodeBlock attemptTransition = CodeBlock.of("");
        if(validator.supportsStateTransition()) {
            attemptTransition = CodeBlock.of("currentData.attemptTransitionTo(data);");
        }

        CodeBlock throwIfSeen = CodeBlock.of("""
                if(seen.contains(currentData)) {
                    throw new $1T(currentData);
                }
                """,
                InfiniteLoop.class);

        if (validator instanceof RecordValidator rv) {
            CodeBlock robotOnlyCode = CodeBlock.of("");
            if(rv.robotStatePresent) {
                var robotFieldOption = rv.fields.stream().filter(f -> f.value().equals(names.robotStateName())).findFirst();
                if (robotFieldOption.isEmpty()) {
                    throw new RuntimeException("Robot state was supposedly present but we couldn't find the field");
                }

                Field<ClassName> robotField = robotFieldOption.get();
                robotOnlyCode = CodeBlock.of("""
                        if(data.$1L() != null) {
                            try {
                                currentData = data.merge(currentData);
                                $3L
                                this.processor.accept(new $2T(data.$1L()));
                            } catch(RuntimeException rex) {
                                e.addSuppressed(rex);
                            }
                        }
                        """,
                        robotField.name(),
                        rv.fieldToInnerClass.get(List.of(robotField)),
                        throwIfSeen
                );
            }

            return CodeBlock.of("""
                            try {
                                $1L

                                currentData = data.merge(currentData);
                                $4L
                                this.processor.accept(data);
                            } catch($2T e) {
                                $3L
                                throw e;
                            }
                            \n""",
                    attemptTransition,
                    InvalidStateTransition.class,
                    robotOnlyCode,
                    throwIfSeen
            );
        } else if (validator instanceof EnumValidator) {
            return CodeBlock.of("""
                    $1L
                    currentData = data;
                    $2L
                    this.processor.accept(data);
                    """,
                    attemptTransition,
                    throwIfSeen);
        }
        throw new RuntimeException("Unknown validator type");
    }

    @Override
    public TypeSpec build() {
        return builder.build();
    }

    @Override
    public ClassName className() {
        return names.internals().transitionQueueName();
    }
}
