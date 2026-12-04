package bot.den.foxflow.validator;

import bot.den.foxflow.*;
import bot.den.foxflow.builders.FieldHelper;
import com.palantir.javapoet.*;
import org.wpilib.util.Pair;
import org.wpilib.units.measure.Time;

import javax.lang.model.element.Modifier;
import java.util.ArrayList;
import java.util.List;

public class InterfaceValidator implements Validator {
    public final List<Pair<String, TypeSpec>> typesToWrite = new ArrayList<>();
    private final ClassName originalTypeName;
    private final ClassName wrappedTypeName;
    private final ClassName pairName;
    private final ClassName timeName;

    public InterfaceValidator(Environment environment) {
        originalTypeName = ClassName.get(environment.element());
        String obfuscatedPackageName = environment.getObfuscatedPackageName(originalTypeName);
        wrappedTypeName = ClassName.get(obfuscatedPackageName, "Data");
        pairName = wrappedTypeName.nestedClass("Pair");
        timeName = wrappedTypeName.nestedClass("Time");

        typesToWrite.add(new Pair<>(obfuscatedPackageName, createRecordWrapper()));
    }

    @Override
    public ClassName originalTypeName() {
        return originalTypeName;
    }

    @Override
    public ClassName wrappedClassName() {
        return wrappedTypeName;
    }

    @Override
    public boolean supportsStateTransition() {
        // All interface classes support transition because we create a new data wrapper
        return true;
    }

    @Override
    public <R> FieldHelper<R> newFieldHelper() {
        throw new UnsupportedOperationException("Not currently supported on interfaces");
    }

    private TypeSpec createRecordWrapper() {
        ParameterizedTypeName attemptsTransitions = ParameterizedTypeName
                .get(
                        ClassName.get(AttemptsTransitions.class),
                        wrappedTypeName
                );

        MethodSpec constructor = MethodSpec
                .constructorBuilder()
                .addParameter(originalTypeName, "data")
                .build();

        MethodSpec fromRecord = MethodSpec
                .methodBuilder("fromRecord")
                .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
                .addParameter(originalTypeName, "data")
                .returns(wrappedTypeName)
                .addStatement("return new $1T(data)", wrappedTypeName)
                .build();

        MethodSpec attemptTransitionTo = MethodSpec
                .methodBuilder("attemptTransitionTo")
                .addAnnotation(Override.class)
                .addAnnotation(AnnotationSpec.builder(SuppressWarnings.class).addMember("value", "\"unchecked\"").build())
                .addModifiers(Modifier.PUBLIC)
                .addParameter(wrappedTypeName, "other")
                .addCode("""
                                if(this.data instanceof $1T ourData) {
                                    ourData.attemptTransitionTo(other.data);
                                }
                                """,
                        AttemptsTransitions.class)
                .build();

        return TypeSpec
                .recordBuilder(wrappedTypeName)
                .addModifiers(Modifier.PUBLIC)
                .addAnnotation(Generated.class)
                .addSuperinterface(attemptsTransitions)
                .recordConstructor(constructor)
                .addMethod(fromRecord)
                .addMethod(attemptTransitionTo)
                .addType(createPair())
                .addType(createTime())
                .build();
    }

    private TypeSpec createPair() {
        MethodSpec dataConstructor = MethodSpec
                .constructorBuilder()
                .addParameter(wrappedTypeName, "a")
                .addParameter(wrappedTypeName, "b")
                .build();

        return TypeSpec
                .recordBuilder(pairName)
                .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
                .recordConstructor(dataConstructor)
                .build();
    }

    private TypeSpec createTime() {
        MethodSpec dataConstructor = MethodSpec
                .constructorBuilder()
                .addParameter(wrappedTypeName, "data")
                .addParameter(Time.class, "time")
                .build();

        return TypeSpec
                .recordBuilder(timeName)
                .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
                .recordConstructor(dataConstructor)
                .build();
    }
}
