package bot.den.foxflow.builders.classes.rules;

import bot.den.foxflow.builders.HasClassName;
import bot.den.foxflow.builders.TypedBuilder;
import bot.den.foxflow.builders.names.Names;
import bot.den.foxflow.exceptions.AmbiguousTransitionSetup;
import bot.den.foxflow.exceptions.DuplicateTimeSetup;
import bot.den.foxflow.validator.EnumValidator;
import bot.den.foxflow.validator.RecordValidator;
import com.palantir.javapoet.*;
import org.wpilib.units.measure.Time;

import javax.lang.model.element.Modifier;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.stream.Stream;

public class RulesBuilder implements TypedBuilder<TypeSpec>, HasClassName {
    private final Names names;
    private final TypeSpec.Builder builder;
    private final TypeName iterableType;

    public RulesBuilder(Names names) {
        this.names = names;

        this.builder = TypeSpec
                .classBuilder(names.rule().list())
                .addModifiers(Modifier.PUBLIC);

        iterableType = ParameterizedTypeName.get(
                ClassName.get(Iterable.class),
                names.rule().name()
        );

        addFields();
        addConstructor();

        addIteration();
        addAddRule();

        addGuardTimeMethod();
        addGuardWhenMethod();
        addGuardAlwaysMethod();
    }

    private void addFields() {
        builder.addField(FieldSpec
                .builder(names.dataTypeName(), "fromState")
                .addModifiers(Modifier.PRIVATE, Modifier.FINAL)
                .build()
        );

        var listType = ParameterizedTypeName.get(
                ClassName.get(List.class),
                names.rule().name()
        );

        builder.addField(FieldSpec
                .builder(listType, "ruleList")
                .addModifiers(Modifier.PRIVATE, Modifier.FINAL)
                .initializer("new $1T<>()", ArrayList.class)
                .build()
        );
    }

    private void addConstructor() {
        builder.addMethod(MethodSpec
                .constructorBuilder()
                .addModifiers(Modifier.PUBLIC)
                .addParameter(names.dataTypeName(), "fromState")
                .addStatement("this.fromState = fromState")
                .build()
        );
    }

    private void addIteration() {
        builder.addSuperinterface(iterableType);

        var iteratorType = ParameterizedTypeName.get(
                ClassName.get(Iterator.class),
                names.rule().name()
        );
        builder.addMethod(MethodSpec
                .methodBuilder("iterator")
                .addModifiers(Modifier.PUBLIC)
                .addAnnotation(Override.class)
                .returns(iteratorType)
                .addStatement("return ruleList.iterator()")
                .build()
        );
    }

    private void addAddRule() {
        var addMethod = MethodSpec
                .methodBuilder("add")
                .addModifiers(Modifier.PUBLIC)
                .addParameter(names.rule().name(), "rule");

        addMethod
                .beginControlFlow("switch(rule.condition())")
                .addStatement("case $1T($2T time) -> guardTime(time)",
                        names.rule().condition().after(),
                        Time.class)
                .addStatement("case $1T _ -> guardWhen(rule)",
                        names.rule().condition().when())
                .addStatement("case $1T _ -> guardAlways(rule)",
                        names.rule().condition().always())
                .addCode("default -> {}")
                .endControlFlow()
                .addStatement("this.ruleList.add(rule)");

        builder.addMethod(addMethod.build());
    }

    private void addGuardTimeMethod() {
        builder.addMethod(MethodSpec
                .methodBuilder("guardTime")
                .addModifiers(Modifier.PRIVATE)
                .addParameter(Time.class, "time")
                .addCode("""
                                    for(var otherRule : ruleList) {
                                        if(otherRule.condition() instanceof $1T($2T otherTime)) {
                                            throw new $3T(
                                                fromState,
                                                time,
                                                otherTime
                                            );
                                        }
                                    }
                                """,
                        names.rule().condition().after(),
                        Time.class,
                        DuplicateTimeSetup.class)
                .build()
        );
    }

    private void addGuardWhenMethod() {
        CodeBlock accumulate = getAccumulateBlock();

        builder.addMethod(MethodSpec
                .methodBuilder("guardWhen")
                .addModifiers(Modifier.PRIVATE)
                .addParameter(names.rule().name(), "rule")
                .addCode("""
                                        var action = rule.action();
                                        if(! (action instanceof $1T($3T toState))) {
                                            return;
                                        }
                                
                                        $4T ourSupplier = (($2T) rule.condition()).supplier();
                                
                                        $3T accumulatedState = null;
                                        $7T iterable = $5T.concat(ruleList.stream(), $5T.of(rule))::iterator;
                                        for(var otherRule : iterable) {
                                            if(! (otherRule.condition() instanceof $2T($4T otherSupplier)) || !otherSupplier.equals(ourSupplier)) {
                                                continue;
                                            }
                                
                                            if(! (otherRule.action() instanceof $1T($3T otherToState))) {
                                                continue;
                                            }
                                
                                            $6L
                                        }
                                """,
                        names.rule().action().transitionTo(),
                        names.rule().condition().when(),
                        names.dataTypeName(),
                        BooleanSupplier.class,
                        Stream.class,
                        accumulate,
                        iterableType)
                .build()
        );
    }

    private void addGuardAlwaysMethod() {
        CodeBlock accumulate = getAccumulateBlock();

        builder.addMethod(MethodSpec
                .methodBuilder("guardAlways")
                .addModifiers(Modifier.PRIVATE)
                .addParameter(names.rule().name(), "rule")
                .addCode("""
                                        var action = rule.action();
                                        if(! (action instanceof $1T($3T toState))) {
                                            return;
                                        }
                                
                                        $3T accumulatedState = null;
                                        $6T iterable = $4T.concat(ruleList.stream(), $4T.of(rule))::iterator;
                                        for(var otherRule : iterable) {
                                            if(! (otherRule.condition() instanceof $2T)) {
                                                continue;
                                            }
                                
                                            if(! (otherRule.action() instanceof $1T($3T otherToState))) {
                                                continue;
                                            }
                                
                                            $5L
                                        }
                                """,
                        names.rule().action().transitionTo(),
                        names.rule().condition().always(),
                        names.dataTypeName(),
                        Stream.class,
                        accumulate,
                        iterableType)
                .build()
        );
    }

    private CodeBlock getAccumulateBlock() {
        CodeBlock throwException = CodeBlock.of(
                "throw new $1T(fromState, toState, accumulatedState);",
                AmbiguousTransitionSetup.class
        );

        CodeBlock accumulate = CodeBlock.of("");
        if (names.validator() instanceof EnumValidator) {
            accumulate = CodeBlock.of("""
                            if(accumulatedState == null) {
                                accumulatedState = otherToState;
                            } else {
                                $1L
                            }
                            """,
                    throwException);
        } else if (names.validator() instanceof RecordValidator) {
            accumulate = CodeBlock.of("""
                            if(accumulatedState == null) {
                                accumulatedState = otherToState;
                            } else if(accumulatedState.canMerge(otherToState)) {
                                accumulatedState = accumulatedState.merge(otherToState);
                            } else {
                                $1L
                            }
                            """,
                    throwException);
        }
        return accumulate;
    }

    @Override
    public ClassName className() {
        return names.rule().list();
    }

    @Override
    public TypeSpec build() {
        return builder.build();
    }
}
