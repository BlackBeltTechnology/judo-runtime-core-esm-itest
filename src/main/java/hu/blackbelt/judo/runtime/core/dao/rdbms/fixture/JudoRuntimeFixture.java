package hu.blackbelt.judo.runtime.core.dao.rdbms.fixture;

/*-
 * #%L
 * JUDO Runtime Core :: ESM :: ITest
 * %%
 * Copyright (C) 2018 - 2023 BlackBelt Technology
 * %%
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License 2.0 which is available at
 * http://www.eclipse.org/legal/epl-2.0.
 *
 * This Source Code may also be made available under the following Secondary
 * Licenses when the conditions for such availability set forth in the Eclipse
 * Public License, v. 2.0 are satisfied: GNU General Public License, version 2
 * with the GNU Classpath Exception which is
 * available at https://www.gnu.org/software/classpath/license.html.
 *
 * SPDX-License-Identifier: EPL-2.0 OR GPL-2.0 WITH Classpath-exception-2.0
 * #L%
 */

import com.google.common.collect.Maps;
import com.google.inject.Module;
import com.google.inject.AbstractModule;
import com.google.inject.*;
import com.google.inject.name.Names;
import com.google.inject.util.Modules;
import hu.blackbelt.epsilon.runtime.execution.impl.BufferedSlf4jLogger;
import hu.blackbelt.judo.dao.api.*;
import hu.blackbelt.judo.dispatcher.api.*;
import hu.blackbelt.judo.framework.compiler.api.CompilerUtil;
import hu.blackbelt.judo.meta.asm.runtime.AsmModel;
import hu.blackbelt.judo.meta.asm.runtime.AsmUtils;
import hu.blackbelt.judo.meta.esm.runtime.EsmEpsilonValidator;
import hu.blackbelt.judo.meta.esm.runtime.EsmModel;
import hu.blackbelt.judo.meta.expression.runtime.ExpressionModel;
import hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel;
import hu.blackbelt.judo.meta.measure.runtime.MeasureModel;
import hu.blackbelt.judo.meta.psm.namespace.Model;
import hu.blackbelt.judo.meta.psm.runtime.PsmModel;
import hu.blackbelt.judo.meta.psm.support.PsmModelResourceSupport;
import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel;
import hu.blackbelt.judo.meta.script.runtime.ScriptModel;
import hu.blackbelt.judo.meta.script.support.ScriptModelResourceSupport;
import hu.blackbelt.judo.runtime.core.DataTypeManager;
import hu.blackbelt.judo.runtime.core.MetricsCollector;
import hu.blackbelt.judo.runtime.core.guice.JudoDefaultModule;
import hu.blackbelt.judo.runtime.core.guice.JudoModelLoader;
import hu.blackbelt.judo.runtime.core.guice.dao.rdbms.hsqldb.JudoHsqldbModule;
import hu.blackbelt.judo.runtime.core.guice.dao.rdbms.postgresql.JudoPostgresqlModule;
import hu.blackbelt.judo.runtime.core.dao.core.collectors.InstanceCollector;
import hu.blackbelt.judo.runtime.core.dao.rdbms.*;
import hu.blackbelt.judo.runtime.core.dao.rdbms.hsqldb.HsqldbDialect;
import hu.blackbelt.judo.runtime.core.dao.rdbms.liquibase.SimpleLiquibaseExecutor;
import hu.blackbelt.judo.runtime.core.dispatcher.DispatcherFunctionProvider;
import hu.blackbelt.judo.runtime.core.query.CustomJoinDefinition;
import hu.blackbelt.judo.runtime.core.query.QueryFactory;
import hu.blackbelt.judo.script.codegen.generator.Script2JavaGenerator;
import hu.blackbelt.judo.tatami.asm2expression.Asm2ExpressionConfiguration;
import hu.blackbelt.judo.tatami.asm2rdbms.Asm2RdbmsTransformationTrace;
import hu.blackbelt.judo.tatami.asm2script.Asm2Script;
import hu.blackbelt.judo.tatami.core.workflow.work.WorkStatus;
import hu.blackbelt.judo.tatami.script2operation.Script2Operation;
import hu.blackbelt.judo.tatami.workflow.*;
import lombok.*;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.common.util.*;
import org.eclipse.emf.ecore.*;
import org.junit.jupiter.api.Assertions;
import org.slf4j.bridge.SLF4JBridgeHandler;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.DefaultTransactionDefinition;
import uk.org.lidalia.sysoutslf4j.context.SysOutOverSLF4J;

import javax.sql.DataSource;
import java.io.File;
import java.io.IOException;
import java.io.Serializable;
import java.lang.reflect.InvocationTargetException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.StreamSupport;

import static hu.blackbelt.judo.framework.compiler.api.CompilerContext.compilerContextBuilder;
import static hu.blackbelt.judo.meta.esm.runtime.EsmEpsilonValidator.calculateEsmValidationScriptURI;
import static hu.blackbelt.judo.meta.esm.runtime.EsmModel.SaveArguments.esmSaveArgumentsBuilder;
import static hu.blackbelt.judo.meta.psm.runtime.PsmModel.SaveArguments.psmSaveArgumentsBuilder;
import static hu.blackbelt.judo.meta.script.runtime.ScriptModel.buildScriptModel;
import static hu.blackbelt.judo.meta.script.support.ScriptModelResourceSupport.scriptModelResourceSupportBuilder;
import static hu.blackbelt.judo.tatami.esm2psm.Esm2Psm.Esm2PsmParameter.esm2PsmParameter;
import static hu.blackbelt.judo.tatami.esm2psm.Esm2Psm.executeEsm2PsmTransformation;
import static org.junit.jupiter.api.Assertions.assertEquals;


@Slf4j
public class JudoRuntimeFixture {

    static {
        SLF4JBridgeHandler.install();
        SysOutOverSLF4J.sendSystemOutAndErrToSLF4J();
    }
    private Script2JavaGenerator scriptGenerator = new Script2JavaGenerator();
    private Map<String, Function<Payload, Payload>> operationImplementations = new ConcurrentHashMap<>();
    private boolean initialized = false;
    private Module databaseModule;
    private MeasureModel measureModel;
    private RdbmsModel rdbmsModel;
    private LiquibaseModel liquibaseModel;
    private ExpressionModel expressionModel;
    private Asm2RdbmsTransformationTrace asm2RdbmsTransformationTrace;
    private ScriptModel scriptModel;

    @Getter
    private Injector injector;

    @Getter
    protected AsmModel asmModel;

    @Getter
    private AsmUtils asmUtils;

    @Getter
    private String modelName;

    @Getter
    private PsmModel psmModel;

    @Setter
    private boolean validateModels = Boolean.parseBoolean(System.getProperty("validateModels", "false"));

    @Setter
    private boolean saveAndReloadModels = Boolean.parseBoolean(System.getProperty("saveAndReloadModels", "false"));

    @Setter
    private boolean markSelectedRangeItems = true;

    @Getter
    private JudoDatasourceFixture rdbmsDatasourceFixture;

    @Getter
    private Dialect dialect;

    @SuppressWarnings("rawtypes")
    @Inject
    DAO dao;

    @Inject
    @Getter
    PayloadValidator payloadValidator;

    @Inject
    @Getter
    MetricsCollector metricsCollector;

    @SuppressWarnings("rawtypes")
    @Inject
    @Getter
    InstanceCollector instanceCollector;

    @Inject
    @Getter
    Dispatcher dispatcher;

    @Inject
    @Getter
    VariableResolver variableResolver;

    @SuppressWarnings("rawtypes")
    @Inject
    IdentifierProvider idProvider;

    @Inject
    @Getter
    Context context;

    @Inject
    @Getter
    QueryFactory queryFactory;

    @Inject
    @Getter
    DataTypeManager dataTypeManager;

    @SuppressWarnings("rawtypes")
    @Inject
    @Getter
    Sequence sequence;

    @Inject
    @Getter
    RdbmsResolver rdbmsResolver;

    @SuppressWarnings("rawtypes")
    @Inject
    @Getter
    RdbmsParameterMapper rdbmsParameterMapper;

    @Inject
    @Getter
    DispatcherFunctionProvider dispatcherFunctionProvider;

    @Inject
    SimpleLiquibaseExecutor simpleLiquibaseExecutor;

    @Setter
    Module extraModule;

    public JudoRuntimeFixture(String modelName) {
        this.modelName = modelName.replaceAll("[^a-zA-Z0-9\\.\\-]", "_");
    }

    public void init(hu.blackbelt.judo.meta.esm.namespace.Model model, JudoDatasourceFixture datasourceFixture) {
        initialized = false;

        try {
            final EsmModel esmModel = createEsmModel(model);

            if (validateModels) {
                if (!esmModel.isValid()) {
                    throw new IllegalStateException("Esm model is invalid:\n" + esmModel.getDiagnosticsAsString());
                }

                try (BufferedSlf4jLogger bufferedLog = new BufferedSlf4jLogger(log)) {
                    EsmEpsilonValidator.validateEsm(bufferedLog, esmModel, calculateEsmValidationScriptURI());
                }
            }

            esmModel.saveEsmModel(esmSaveArgumentsBuilder()
                    .file(new File("target/test-classes/" + modelName + "-esm.model"))
                    .build());

            java.lang.String createdSourceModelName = "urn:psm.judo-meta-psm";
            PsmModel psmModel = PsmModel.buildPsmModel().uri(URI.createURI(createdSourceModelName)).build();

            executeEsm2PsmTransformation(esm2PsmParameter()
                    .esmModel(esmModel)
                    .psmModel(psmModel));

            psmModel.savePsmModel(psmSaveArgumentsBuilder()
                    .file(new File("target/test-classes/" + modelName + "-psm.model"))
                    .build());

            init(PsmModelResourceSupport
                    .psmModelResourceSupportBuilder()
                    .resourceSet(psmModel.getResourceSet()).uri(psmModel.getUri()).build()
                    .getStreamOf(Model.class).findFirst().get(), datasourceFixture);

        } catch (Throwable e) {
            log.error("Exception in RdbmDaoFixture.init: ", e);
        }
    }

    @SuppressWarnings("unchecked")
	public void init(Model model, JudoDatasourceFixture datasourceFixture) {
        initialized = false;

        try {
            this.psmModel = createPsmModel(model);
            this.rdbmsDatasourceFixture = datasourceFixture;

            final PsmDefaultWorkflow defaultWorkflow = new PsmDefaultWorkflow(
                    DefaultWorkflowSetupParameters.defaultWorkflowSetupParameters()
                            .psmModel(psmModel)
                            .ignorePsm2MeasureTrace(true)
                            .ignoreAsm2jaxrsapi(true)
                            .ignoreAsm2Openapi(true)
                            .ignoreAsm2Keycloak(true)
                            .ignoreScript2Operation(true)
                            .validateModels(validateModels)
                            .runInParallel(false)
                            .dialectList(Collections.singletonList(rdbmsDatasourceFixture.getDialect())));

            Asm2ExpressionConfiguration asm2ExpressionConfiguration = new Asm2ExpressionConfiguration();
            asm2ExpressionConfiguration.setResolveOnlyCurrentLambdaScope(false);
            defaultWorkflow.getTransformationContext().put(asm2ExpressionConfiguration);

            try {
                assertEquals(WorkStatus.COMPLETED, defaultWorkflow.startDefaultWorkflow().getStatus());
            } catch (Exception e) {
                Assertions.fail("Transformation failed with exception", e);
            }

            File modelDirectory = new File("target/test-classes/");

            DefaultWorkflowSave.saveModels(defaultWorkflow.getTransformationContext(),
                    modelDirectory,
                    Collections.singletonList(rdbmsDatasourceFixture.getDialect()));

            Module datasourceModule = new AbstractModule() {
                @Override
                public void configure() {
                    binder().bind(DataSource.class).toInstance(rdbmsDatasourceFixture.getDataSource());
                    binder().bind(PlatformTransactionManager.class).toInstance(rdbmsDatasourceFixture.getTransactionManager());
                }
            };

            if (rdbmsDatasourceFixture.getDialect().equals("hsqldb")) {
                dialect = new HsqldbDialect();
                databaseModule = Modules
                        .override(JudoHsqldbModule.builder().build())
                        .with(datasourceModule);
            } else if (rdbmsDatasourceFixture.getDialect().equals("postgresql")) {
                dialect = new HsqldbDialect();
                databaseModule = Modules
                        .override(JudoPostgresqlModule.builder().build())
                        .with(datasourceModule);
            } else {
                throw new IllegalArgumentException("Unknown dialect: " + rdbmsDatasourceFixture.getDialect());
            }

            JudoModelLoader judoModelLoader;

            if (!saveAndReloadModels) {
                asmModel = defaultWorkflow.getTransformationContext().getByClass(AsmModel.class).get();
                measureModel = defaultWorkflow.getTransformationContext().getByClass(MeasureModel.class).get();
                rdbmsModel = defaultWorkflow.getTransformationContext().get(RdbmsModel.class, "rdbms:" + rdbmsDatasourceFixture.getDialect()).get();
                liquibaseModel = defaultWorkflow.getTransformationContext().get(LiquibaseModel.class, "liquibase:" + rdbmsDatasourceFixture.getDialect()).get();
                expressionModel = defaultWorkflow.getTransformationContext().getByClass(ExpressionModel.class).get();
                scriptModel = defaultWorkflow.getTransformationContext().getByClass(ScriptModel.class).get();
                asm2RdbmsTransformationTrace = defaultWorkflow.getTransformationContext().get(Asm2RdbmsTransformationTrace.class, "asm2rdbmstrace:" + rdbmsDatasourceFixture.getDialect()).get();
                judoModelLoader = JudoModelLoader.builder()
                        .asmModel(asmModel)
                        .rdbmsModel(rdbmsModel)
                        .measureModel(measureModel)
                        .expressionModel(expressionModel)
                        .liquibaseModel(liquibaseModel)
                        .asm2rdbms(asm2RdbmsTransformationTrace)
                        .build();
            } else {
                judoModelLoader =  JudoModelLoader.loadFromURL(modelName, modelDirectory.toURI(), dialect, false);
                asmModel = judoModelLoader.getAsmModel();
                measureModel = judoModelLoader.getMeasureModel();
                rdbmsModel = judoModelLoader.getRdbmsModel();
                liquibaseModel = judoModelLoader.getLiquibaseModel();
                expressionModel = judoModelLoader.getExpressionModel();
                asm2RdbmsTransformationTrace = judoModelLoader.getAsm2rdbms();

                ScriptModel scriptModel = buildScriptModel()
                        .name(modelName)
                        .build();

                Asm2Script.executeAsm2Script(
                        Asm2Script.Asm2ScriptParameter.asm2ScriptParameter()
                                .asmModel(asmModel)
                                .measureModel(measureModel)
                                .scriptModel(scriptModel));

            }

            this.asmUtils = new AsmUtils(asmModel.getResourceSet());
            Module judoDefaultModule = JudoDefaultModule.builder()
                    .injectModulesTo(this)
                    .judoModelLoader(judoModelLoader)
                    .build();
            Module tesModule = null;

            if (extraModule != null ) {
                tesModule = Modules.combine(databaseModule, Modules.override(judoDefaultModule).with(extraModule));
            } else {
                tesModule = Modules.combine(databaseModule, judoDefaultModule);;
            }
            injector = Guice.createInjector(tesModule);
            this.initialized = true;

            final Map<EOperation, Function<Payload, Payload>> scripts = new HashMap<>();

            Map<String, String> sourceCodesByFqName = Maps.newHashMap();
            ScriptModelResourceSupport scriptModelResourceSupport =
                    scriptModelResourceSupportBuilder().resourceSet(scriptModel.getResourceSet()).build();
            StringBuilder sourceCodeText = new StringBuilder();

            CompositeClassLoader compositeClassLoader = new CompositeClassLoader(Script2Operation.class.getClassLoader());

            scriptModelResourceSupport.getStreamOfScriptBindingOperationBinding()
                    .forEach(binding -> {
                        String packageName = scriptGenerator.generatePackageName(binding.getTypeName());
                        String unitName = scriptGenerator.generateClassName(binding.getOperationName());
                        String sourceCode = String.valueOf(scriptGenerator.generate(binding.getScript(), binding));
                        String[] lines = sourceCode.split("\n");
                        for (int i = 0; i < lines.length; i++) {
                            sourceCodeText.append("/*" + (i + 1) + "*/ " + lines[i]);
                            sourceCodeText.append("\n");
                        }
                        sourceCodesByFqName.put(packageName + "." + unitName, sourceCode);
                    });
            log.debug(sourceCodeText.toString());

            // Write to filesystem
            File sourceCodeDirectory = new File("target/test-classes/" + modelName + "/operations");
            if (sourceCodeDirectory.exists()) {
                Files.walk(sourceCodeDirectory.toPath())
                        .sorted(Comparator.reverseOrder())
                        .map(Path::toFile)
                        .forEach(File::delete);
            }
            sourceCodeDirectory.mkdirs();
            sourceCodesByFqName.entrySet().stream().forEach(e -> {
                File outFile = new File(sourceCodeDirectory, e.getKey().replaceAll("\\.", "/" ) + ".java");
                outFile.getParentFile().mkdirs();
                try {
                    Files.write(outFile.toPath(), e.getValue().getBytes(StandardCharsets.UTF_8));
                } catch (IOException ioException) {
                    throw new RuntimeException("Could not write file: " + outFile.getAbsolutePath(), ioException);
                }
            });

            if (!sourceCodesByFqName.isEmpty()) {
                @SuppressWarnings("rawtypes")
                Iterable<Class> compiled = CompilerUtil.compileAsClass(compilerContextBuilder()
                        .classLoader(compositeClassLoader)
                        .useEclipseCompiler(true)
                        .compilationFiles(listjavaFileTree(sourceCodeDirectory))
// Compilation from inmemory source code
//                        .compilationUnits(
//                                sourceCodesByFqName.entrySet().stream()
//                                        .map(
//                                                e -> JavaFileObjects.forSourceLines(e.getKey(), e.getValue()))
//                                        .collect(Collectors.toList())
//                        )
                        .build());

                scriptModelResourceSupport.getStreamOfScriptBindingOperationBinding()
                        .forEach(binding -> {
                            Function<Payload, Payload> operationImplementation = StreamSupport.stream(compiled.spliterator(), false)
                                    .filter(clazz -> Function.class.isAssignableFrom(clazz))
                                    .filter(clazz -> clazz.getSimpleName().equalsIgnoreCase(binding.getOperationName()))
                                    .map(aClass -> {
                                        try {
                                            return aClass.getDeclaredConstructor().newInstance();
                                        } catch (Exception e) {
                                            throw new RuntimeException(e);
                                        }
                                    }).map(instance -> (Function<Payload, Payload>) instance)
                                    .findAny().get();
                            String operationFqName = String.format("%s#%s", binding.getTypeName(), binding.getOperationName()).replaceAll("::", ".");
                            scripts.put(asmUtils.resolveOperation(operationFqName).get(), operationImplementation);
                            operationImplementations.put(binding.getOperationName(), operationImplementation);

                            @SuppressWarnings("rawtypes")
                            Class aClass = operationImplementation.getClass();
                            try {
                                aClass.getMethod("setDao", DAO.class).invoke(operationImplementation, getDao());
                                aClass.getMethod("setDispatcher", Dispatcher.class).invoke(operationImplementation, getDispatcher());
                                aClass.getMethod("setIdProvider", IdentifierProvider.class).invoke(operationImplementation, getIdProvider());
                                aClass.getMethod("setAsmModel", AsmModel.class).invoke(operationImplementation, asmModel);
                                aClass.getMethod("setVariableResolver", VariableResolver.class).invoke(operationImplementation, getVariableResolver());
                            } catch (NoSuchMethodException | IllegalAccessException | InvocationTargetException e) {
                                throw new RuntimeException(e);
                            }

                        });
            }
            getDispatcherFunctionProvider().getScriptFunctions().putAll(scripts);
        } catch (Exception e) {
            log.error("Exception in RdbmDaoFixture.init: ", e);
        }
    }

    public void dropDatabase() {
        if (simpleLiquibaseExecutor != null && rdbmsDatasourceFixture.dataSource != null && liquibaseModel != null) {
            simpleLiquibaseExecutor.dropDatabase(rdbmsDatasourceFixture.dataSource, liquibaseModel);
        }
    }


    public void addCustomJoinDefinition(final EReference reference, final CustomJoinDefinition customJoinDefinition) {
        getQueryFactory().getCustomJoinDefinitions().put(reference, customJoinDefinition);
    }

    public List<Payload> getContents(String fqName, String... references) {
        List<Payload> result = new ArrayList<>();
        EClass classByFQName = getAsmClass(fqName);
        List<Payload> classPayloads = getDao().getAllOf(classByFQName);
        result.addAll(classPayloads);
        for (String referenceName : references) {
            classByFQName.getEAllReferences().stream().filter(ref -> ref.getName().equals(referenceName)).findAny().ifPresent(ref -> {
                for (Payload payload : classPayloads) {
                    List<Payload> navigationResultAt = getDao().getNavigationResultAt((UUID) payload.get(getIdProvider().getName()), ref);
                    result.addAll(navigationResultAt);
                }
            });
        }
        return result;
    }

    public Payload getFromDb(Payload payload) {
        String classFqName = payload.getAs(String.class, "__toType");
        EClass classByFqName = getAsmClass(classFqName);
        UUID uuid = payload.getAs(UUID.class, getIdProvider().getName());
        return (Payload) getDao().getByIdentifier(classByFqName, uuid).get();

    }

    @Deprecated
    public EClass getAsmClass(String fqName) {
        return asmUtils.getClassByFQName(fqName).orElseThrow();
    }

    public Optional<EClass> getAsmClassOpt(String fqName) {
        return asmUtils.getClassByFQName(fqName);
    }

    public Optional<EAttribute> getAsmAttributeOf(EClass container, String name) {
        return container.getEAllAttributes().stream().filter(a -> a.getName().equals(name)).findFirst();
    }

    public Optional<EReference> getAsmReferenceOf(EClass container, String name) {
        return container.getEAllReferences().stream().filter(r -> r.getName().equals(name)).findFirst();
    }

    public Map<String, Function<Payload, Payload>> getOperationImplementations() {
        return Collections.unmodifiableMap(operationImplementations);
    }

    public boolean isInitialized() {
        return initialized;
    }

    private PsmModel createPsmModel(Model model) {
        java.lang.String createdSourceModelName = "urn:psm.judo-meta-psm";
        PsmModel psmModel = PsmModel.buildPsmModel().uri(URI.createURI(createdSourceModelName)).build();
        psmModel.addContent(model);
        return psmModel;
    }

    private EsmModel createEsmModel(hu.blackbelt.judo.meta.esm.namespace.Model model) {
        java.lang.String createdSourceModelName = "urn:esm.judo-meta-esm";
        EsmModel esmModel = EsmModel.buildEsmModel().uri(URI.createURI(createdSourceModelName)).build();
        esmModel.addContent(model);
        return esmModel;
    }

    @SuppressWarnings("unchecked")
    public IdentifierProvider<UUID> getIdProvider() {
        return idProvider;
    }

    @SuppressWarnings("unchecked")
    public DAO<Serializable> getDao() {
        return dao;
    }

    @SneakyThrows
    public <R> R runInTransaction(Supplier<R> executable) {
        return rdbmsDatasourceFixture.runInTransaction(executable);
    }

    @SneakyThrows
    public TransactionStatus beginTransaction() {
        return getRdbmsDatasourceFixture().getTransactionManager().getTransaction(new DefaultTransactionDefinition());
    }

    @SneakyThrows
    public void commitTransaction(TransactionStatus transactionStatus) {
        getRdbmsDatasourceFixture().getTransactionManager().commit(transactionStatus);
    }

    @SneakyThrows
    public void rollbackTransaction(TransactionStatus transactionStatus) {
        getRdbmsDatasourceFixture().getTransactionManager().rollback(transactionStatus);
    }

    private static Collection<File> listjavaFileTree(File dir) {
        Set<File> fileTree = new HashSet<File>();
        if(dir == null || dir.listFiles() == null) {
            return fileTree;
        }
        for (File entry : dir.listFiles()) {
            if (entry.isFile() && entry.getAbsolutePath().endsWith(".java")) {
                fileTree.add(entry);
            }
            else if (entry.isDirectory()) {
                fileTree.addAll(listjavaFileTree(entry));
            }
        }
        return fileTree;
    }

}
