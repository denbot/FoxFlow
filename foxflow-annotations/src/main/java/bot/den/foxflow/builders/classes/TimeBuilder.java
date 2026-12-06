package bot.den.foxflow.builders.classes;

import bot.den.foxflow.Generated;
import bot.den.foxflow.builders.HasClassName;
import bot.den.foxflow.builders.names.Names;
import bot.den.foxflow.builders.TypedBuilder;
import com.palantir.javapoet.ClassName;
import com.palantir.javapoet.MethodSpec;
import com.palantir.javapoet.TypeSpec;
import org.wpilib.units.measure.Time;

import javax.lang.model.element.Modifier;

public class TimeBuilder implements TypedBuilder<TypeSpec>, HasClassName {
    private final Names names;
    private final TypeSpec.Builder builder;

    public TimeBuilder(Names names) {
        this.names = names;

        builder = TypeSpec.recordBuilder(names.internals().timeName())
                .addModifiers(Modifier.PUBLIC)
                .addAnnotation(Generated.class);

        addConstructor();
    }

    private void addConstructor() {
        MethodSpec dataConstructor = MethodSpec
                .constructorBuilder()
                .addParameter(names.dataTypeName(), "data")
                .addParameter(Time.class, "time")
                .build();

        builder.recordConstructor(dataConstructor);
    }

    @Override
    public TypeSpec build() {
        return builder.build();
    }

    @Override
    public ClassName className() {
        return names.internals().timeName();
    }
}
