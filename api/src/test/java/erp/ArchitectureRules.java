package erp;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import org.springframework.web.bind.annotation.RequestMapping;

/** The onion inside a module and the borders between modules, for any root package. */
enum ArchitectureRules {
    DOMAIN_IS_PLAIN_JAVA {
        @Override
        ArchRule in(String root) {
            return noClasses()
                    .that()
                    .resideInAPackage(root + "..domain..")
                    .should()
                    .dependOnClassesThat()
                    .resideOutsideOfPackages("java..", root + "..domain..")
                    .orShould()
                    .dependOnClassesThat()
                    .resideInAnyPackage("java.sql..", "java.net.http..");
        }
    },
    APPLICATION_KNOWS_NO_TECHNOLOGY {
        @Override
        ArchRule in(String root) {
            return noClasses()
                    .that()
                    .resideInAPackage(root + "..application..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(
                            "jakarta..",
                            "java.sql..",
                            "javax.sql..",
                            "java.net.http..",
                            "org.hibernate..",
                            "org.springframework.dao..",
                            "org.springframework.data..",
                            "org.springframework.http..",
                            "org.springframework.jdbc..",
                            "org.springframework.orm..",
                            "org.springframework.web..");
        }
    },
    ONLY_ADAPTERS_KNOW_ADAPTERS {
        @Override
        ArchRule in(String root) {
            return noClasses()
                    .that()
                    .resideInAPackage(root + "..")
                    .and()
                    .resideOutsideOfPackage(root + "..adapter..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAPackage(root + "..adapter..");
        }
    },
    WEB_DOES_NOT_KNOW_DB {
        @Override
        ArchRule in(String root) {
            return noClasses()
                    .that()
                    .resideInAPackage(root + "..adapter.web..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAPackage(root + "..adapter.db..");
        }
    },
    DB_DOES_NOT_KNOW_WEB {
        @Override
        ArchRule in(String root) {
            return noClasses()
                    .that()
                    .resideInAPackage(root + "..adapter.db..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAPackage(root + "..adapter.web..");
        }
    },
    MODULES_SEE_ONLY_ROOT_PACKAGES {
        @Override
        ArchRule in(String root) {
            return classes().that().resideInAPackage(root + "..").should(useOnlyRootPackages(root));
        }
    },
    MODULES_HAVE_NO_CYCLES {
        @Override
        ArchRule in(String root) {
            return slices().matching(root + ".(*)..").should().beFreeOfCycles();
        }
    },
    REPOSITORIES_CANNOT_SAVE {
        @Override
        ArchRule in(String root) {
            return noClasses()
                    .that()
                    .resideInAPackage(root + "..")
                    .should()
                    .beAssignableTo("org.springframework.data.repository.CrudRepository");
        }
    },

    ENDPOINTS_SAY_WHO_MAY_CALL_THEM {
        @Override
        ArchRule in(String root) {
            return methods()
                    .that()
                    .areDeclaredInClassesThat()
                    .resideInAPackage(root + "..")
                    .and()
                    .areMetaAnnotatedWith(RequestMapping.class)
                    .should()
                    .beAnnotatedWith("erp.shared.adapter.web.PublicEndpoint")
                    .orShould()
                    .beAnnotatedWith("erp.shared.adapter.web.SignedIn")
                    .orShould()
                    .beAnnotatedWith("erp.shared.adapter.web.RequirePermission");
        }
    };

    abstract ArchRule in(String root);

    private static ArchCondition<JavaClass> useOnlyRootPackages(String root) {
        return new ArchCondition<>("use only the root package of another module") {
            @Override
            public void check(JavaClass source, ConditionEvents events) {
                var own = moduleOf(root, source);
                for (var dependency : source.getDirectDependenciesFromSelf()) {
                    var target = dependency.getTargetClass();
                    var other = moduleOf(root, target);
                    if (!other.isEmpty()
                            && !other.equals(own)
                            && !other.equals("shared")
                            && !target.getPackageName().equals(root + "." + other)) {
                        events.add(
                                SimpleConditionEvent.violated(source, dependency.getDescription()));
                    }
                }
            }
        };
    }

    /** The first package below the root, or an empty text for classes outside modules. */
    private static String moduleOf(String root, JavaClass type) {
        var prefix = root + ".";
        var name = type.getPackageName();
        return name.startsWith(prefix) ? name.substring(prefix.length()).split("\\.")[0] : "";
    }
}
