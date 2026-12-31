## Context

Part of feature: **karaf45-jakarta-runtime**

## Upstream Changes

## Upstream Module Changes

### cxf-jaxrs-application-manager

**API Surface:**

- `src/main/java/hu/blackbelt/jaxrs/CxfServerManager.java: public void startApplication(final Long applicationId, final Application application, final Bundle registeringBundle, final List<Object> providers)`

- `src/main/java/hu/blackbelt/jaxrs/osgi/BundleDelegatingClassLoader.java: public class BundleDelegatingClassLoader extends ClassLoader`

- `src/main/java/hu/blackbelt/jaxrs/osgi/BundleDelegatingClassLoader.java: @Override`

- `src/main/java/hu/blackbelt/jaxrs/osgi/BundleDelegatingClassLoader.java: @Override`

- `src/main/java/hu/blackbelt/jaxrs/osgi/BundleDelegatingClassLoader.java: @Override`

- `src/main/java/hu/blackbelt/jaxrs/osgi/BundleDelegatingClassLoader.java: @Override`

- `src/main/java/hu/blackbelt/jaxrs/osgi/BundleDelegatingClassLoader.java: public Bundle getBundle()`

- `src/main/java/hu/blackbelt/jaxrs/osgi/CXFExtensionBundleListener.java: @Override`

- `src/main/java/hu/blackbelt/jaxrs/osgi/CXFExtensionBundleListener.java: public void bundleChanged(BundleEvent event)`

- `src/main/java/hu/blackbelt/jaxrs/osgi/CXFExtensionBundleListener.java: @Override`

- `src/main/java/hu/blackbelt/jaxrs/osgi/CXFExtensionBundleListener.java: public Object load(ClassLoader cl, Bus b)`

- `src/main/java/hu/blackbelt/jaxrs/osgi/CXFExtensionBundleListener.java: @Override`

- `src/main/java/hu/blackbelt/jaxrs/osgi/CXFExtensionBundleListener.java: @Override`

- `src/main/java/hu/blackbelt/jaxrs/osgi/CXFExtensionBundleListener.java: public Extension cloneNoObject()`

- `src/main/java/hu/blackbelt/jaxrs/osgi/CxfOsgiActivator.java: public class CxfOsgiActivator implements BundleActivator`

- `src/main/java/hu/blackbelt/jaxrs/osgi/CxfOsgiActivator.java: @Override`

- `src/main/java/hu/blackbelt/jaxrs/osgi/CxfOsgiActivator.java: public void start(BundleContext context)`

- `src/main/java/hu/blackbelt/jaxrs/osgi/CxfOsgiActivator.java: @Override`

- `src/main/java/hu/blackbelt/jaxrs/osgi/CxfOsgiActivator.java: public void stop(BundleContext context)`

- `src/main/java/hu/blackbelt/jaxrs/osgi/HttpServiceTrackerCust.java: @Override`

- `src/main/java/hu/blackbelt/jaxrs/osgi/HttpServiceTrackerCust.java: public void removedService(ServiceReference<HttpService> reference, HttpService service)`

- `src/main/java/hu/blackbelt/jaxrs/osgi/HttpServiceTrackerCust.java: @Override`

- `src/main/java/hu/blackbelt/jaxrs/osgi/HttpServiceTrackerCust.java: public void modifiedService(ServiceReference<HttpService> reference, HttpService service)`

- `src/main/java/hu/blackbelt/jaxrs/osgi/HttpServiceTrackerCust.java: @Override`

- `src/main/java/hu/blackbelt/jaxrs/osgi/HttpServiceTrackerCust.java: public HttpService addingService(ServiceReference<HttpService> reference)`

- `src/main/java/hu/blackbelt/jaxrs/osgi/ServletExporter.java: @Override`

- `src/main/java/hu/blackbelt/jaxrs/osgi/ServletExporter.java: public void updated(Dictionary properties) throws ConfigurationException`

- `src/test/java/hu/blackbelt/jaxrs/CxfServerManagerTest.java: public class CxfServerManagerTest`

- `src/test/java/hu/blackbelt/jaxrs/CxfServerManagerTest.java: public void setUp() throws Exception`

- `src/test/java/hu/blackbelt/jaxrs/CxfServerManagerTest.java: @Override`

- `src/test/java/hu/blackbelt/jaxrs/CxfServerManagerTest.java: public Bus getBus()`

- `src/test/java/hu/blackbelt/jaxrs/CxfServerManagerTest.java: public void tearDown()`

- `src/test/java/hu/blackbelt/jaxrs/CxfServerManagerTest.java: public void usesBundleThatRegisteredTheApplication()`

- `src/test/java/hu/blackbelt/jaxrs/CxfServerManagerTest.java: public void usesBundleOfApplicationClassWhenServiceIsAlreadyUnregistered()`

- `src/test/java/hu/blackbelt/jaxrs/CxfServerManagerTest.java: public void keepsBundleOnRestart()`

- `src/test/java/hu/blackbelt/jaxrs/CxfServerManagerTest.java: @Override`

- `src/test/java/hu/blackbelt/jaxrs/CxfServerManagerTest.java: @Override`

- `src/test/java/hu/blackbelt/jaxrs/CxfServerManagerTest.java: public Map<String, Object> getProperties()`

- `src/test/java/hu/blackbelt/jaxrs/CxfServerManagerTest.java: public String get()`

- `src/test/java/hu/blackbelt/jaxrs/CxfServerManagerTest.java: @Override`

- `src/test/java/hu/blackbelt/jaxrs/CxfServerManagerTest.java: public Bundle getBundle()`

- `src/test/java/hu/blackbelt/jaxrs/CxfServerManagerTest.java: @Override`


**Files changed:** 27

- `AGENTS.md`

- `CHANGELOG.md`

- `README.md`

- `examples/echo/Echo.java`

- `llms.txt`

- `.../changes/karaf45-jakarta-runtime/.openspec.yaml`

- `openspec/changes/karaf45-jakarta-runtime/design.md`

- `.../changes/karaf45-jakarta-runtime/proposal.md`

- `.../specs/application-management/spec.md`

- `.../specs/cxf-server/spec.md`

- `.../specs/providers/spec.md`

- `openspec/changes/karaf45-jakarta-runtime/tasks.md`

- `pom.xml`

- `.../hu/blackbelt/jaxrs/ApplicationManager.java`

- `.../java/hu/blackbelt/jaxrs/ApplicationStore.java`

- `.../java/hu/blackbelt/jaxrs/CxfServerManager.java`

- `.../java/hu/blackbelt/jaxrs/ServerManager.java`

- `.../hu/blackbelt/jaxrs/SharedProviderStore.java`

- `.../jaxrs/application/BasicApplication.java`

- `.../jaxrs/osgi/BundleDelegatingClassLoader.java`


### karaf-features


**Files changed:** 20

- `AGENTS.md`

- `karaf-features-apache-arrow/pom.xml`

- `.../src/main/feature/feature.xml`

- `karaf-features-common/pom.xml`

- `karaf-features-common/src/main/feature/feature.xml`

- `karaf-features-eclipse-emf/pom.xml`

- `karaf-features-google/pom.xml`

- `karaf-features-google/src/main/feature/feature.xml`

- `karaf-features-jackson/pom.xml`

- `.../src/main/feature/feature.xml`

- `karaf-features-jasperreports/pom.xml`

- `karaf-features-jxls/pom.xml`

- `.../src/main/feature/feature.xml`

- `karaf-features-xdocreport/pom.xml`

- `.../src/main/feature/feature.xml`

- `.../changes/karaf45-jakarta-runtime/.openspec.yaml`

- `openspec/changes/karaf45-jakarta-runtime/design.md`

- `.../changes/karaf45-jakarta-runtime/proposal.md`

- `openspec/changes/karaf45-jakarta-runtime/tasks.md`

- `pom.xml`


### mapper


**Files changed:** 10

- `AGENTS.md`

- `README.md`

- `.../blackbelt/mapper/itest/CoercerServiceTest.java`

- `.../changes/karaf45-jakarta-runtime/.openspec.yaml`

- `openspec/changes/karaf45-jakarta-runtime/design.md`

- `.../changes/karaf45-jakarta-runtime/proposal.md`

- `.../karaf45-jakarta-runtime/specs/features/spec.md`

- `.../specs/mapper-itest/spec.md`

- `openspec/changes/karaf45-jakarta-runtime/tasks.md`

- `pom.xml`


### openapi-generator-cxf-jaxrs-client-osgi-ds

**API Surface:**

- `src/test/java/hu/blackbelt/openapi/JakartaOutputTest.java: public class JakartaOutputTest`

- `src/test/java/hu/blackbelt/openapi/JakartaOutputTest.java: public static final TemporaryFolder OUTPUT = new TemporaryFolder()`

- `src/test/java/hu/blackbelt/openapi/JakartaOutputTest.java: public static void generate()`

- `src/test/java/hu/blackbelt/openapi/JakartaOutputTest.java: public void generatedFilesDoNotUseOldApis()`

- `src/test/java/hu/blackbelt/openapi/JakartaOutputTest.java: public void generatedCodeUsesJakarta()`

- `src/test/java/hu/blackbelt/openapi/JakartaOutputTest.java: public void generatedPomTargetsCxf4()`


**Files changed:** 17

- `AGENTS.md`

- `README.md`

- `llms.txt`

- `.../changes/karaf45-jakarta-runtime/.openspec.yaml`

- `openspec/changes/karaf45-jakarta-runtime/design.md`

- `.../changes/karaf45-jakarta-runtime/proposal.md`

- `.../karaf45-jakarta-runtime/specs/codegen/spec.md`

- `openspec/changes/karaf45-jakarta-runtime/tasks.md`

- `pom.xml`

- `.../codegen/JavaCXFClientOsgiDsCodegen.java`

- `.../resources/JavaJaxRS/cxf/osgi/ds/api.mustache`

- `.../JavaJaxRS/cxf/osgi/ds/api_test.mustache`

- `.../resources/JavaJaxRS/cxf/osgi/ds/model.mustache`

- `.../cxf/osgi/ds/modelServiceActivator.mustache`

- `.../resources/JavaJaxRS/cxf/osgi/ds/pojo.mustache`

- `.../resources/JavaJaxRS/cxf/osgi/ds/pom.mustache`

- `.../hu/blackbelt/openapi/JakartaOutputTest.java`


### osgi-asciidoc-converter


**Files changed:** 8

- `AGENTS.md`

- `llms.txt`

- `.../changes/karaf45-jakarta-runtime/.openspec.yaml`

- `openspec/changes/karaf45-jakarta-runtime/design.md`

- `.../changes/karaf45-jakarta-runtime/proposal.md`

- `.../karaf45-jakarta-runtime/specs/itest/spec.md`

- `openspec/changes/karaf45-jakarta-runtime/tasks.md`

- `pom.xml`


### osgi-configuration-mapper

**API Surface:**

- `src/test/java/hu/blackbelt/configuration/mapper/DefaultTemplatedConfigSetTest.java: public void init() throws IOException, InvalidSyntaxException, InterruptedException`


**Files changed:** 12

- `AGENTS.md`

- `CONTRIBUTING.md`

- `README.md`

- `.../changes/karaf45-jakarta-runtime/.openspec.yaml`

- `openspec/changes/karaf45-jakarta-runtime/design.md`

- `.../changes/karaf45-jakarta-runtime/proposal.md`

- `.../specs/configuration-mapper/spec.md`

- `openspec/changes/karaf45-jakarta-runtime/tasks.md`

- `pom.xml`

- `src/main/bindings/SkipElementProperties.xjc`

- `.../OsgiTemplatedConfigurationSetHandler.java`

- `.../mapper/DefaultTemplatedConfigSetTest.java`


### java-embedded-compiler


**Files changed:** 22

- `AGENTS.md`

- `CONTRIBUTING.md`

- `README.md`

- `java-embedded-compiler-ecj/pom.xml`

- `.../compiler/ecj/EclipseCompilerUtilTest.java`

- `.../rest/northwind/services/CategoryInfo.java`

- `.../rest/northwind/services/CategoryInfo.java`

- `.../src/test/resources/jakarta.ws.rs-api-4.0.0.jar`

- `.../src/test/resources/javax.ws.rs-api-2.1.1.jar`

- `java-embedded-compiler-jdt/pom.xml`

- `.../api/filemanager/JdtCompilerUtilTest.java`

- `.../rest/northwind/services/CategoryInfo.java`

- `.../rest/northwind/services/CategoryInfo.java`

- `.../src/test/resources/jakarta.ws.rs-api-4.0.0.jar`

- `.../src/test/resources/javax.ws.rs-api-2.1.1.jar`

- `llms.txt`

- `.../changes/karaf45-jakarta-runtime/.openspec.yaml`

- `openspec/changes/karaf45-jakarta-runtime/design.md`

- `.../changes/karaf45-jakarta-runtime/proposal.md`

- `.../specs/integration-tests/spec.md`


### osgi-email


**Files changed:** 14

- `AGENTS.md`

- `README.md`

- `llms.txt`

- `.../changes/karaf45-jakarta-runtime/.openspec.yaml`

- `openspec/changes/karaf45-jakarta-runtime/design.md`

- `.../changes/karaf45-jakarta-runtime/proposal.md`

- `.../specs/integration-tests/spec.md`

- `.../specs/karaf-features/spec.md`

- `openspec/changes/karaf45-jakarta-runtime/tasks.md`

- `osgi-email-itest/pom.xml`

- `.../src/test/resources/test-features.xml`

- `osgi-email-karaf-features/pom.xml`

- `.../src/main/feature/feature.xml`

- `pom.xml`


### judo-meta-jql


**Files changed:** 8

- `AGENTS.md`

- `.../changes/karaf45-jakarta-runtime/.openspec.yaml`

- `openspec/changes/karaf45-jakarta-runtime/design.md`

- `.../changes/karaf45-jakarta-runtime/proposal.md`

- `.../specs/osgi-itest/spec.md`

- `openspec/changes/karaf45-jakarta-runtime/tasks.md`

- `osgi-itest/src/test/resources/test-features.xml`

- `pom.xml`


### judo-meta-jsl


**Files changed:** 7

- `AGENTS.md`

- `.../changes/karaf45-jakarta-runtime/.openspec.yaml`

- `openspec/changes/karaf45-jakarta-runtime/design.md`

- `.../changes/karaf45-jakarta-runtime/proposal.md`

- `openspec/changes/karaf45-jakarta-runtime/tasks.md`

- `osgi-itest/src/test/resources/test-features.xml`

- `pom.xml`


### judo-zeta


**Files changed:** 12

- `AGENTS.md`

- `README.md`

- `docs/validation/architecture/overview.md`

- `docs/validation/reference/troubleshooting.md`

- `.../changes/karaf45-jakarta-runtime/.openspec.yaml`

- `openspec/changes/karaf45-jakarta-runtime/design.md`

- `.../changes/karaf45-jakarta-runtime/proposal.md`

- `openspec/changes/karaf45-jakarta-runtime/tasks.md`

- `.../java/hu/blackbelt/judo/zeta/itest/AGENTS.md`

- `osgi-itest/src/test/resources/AGENTS.md`

- `osgi-itest/src/test/resources/test-features.xml`

- `pom.xml`


### osgi-filestore

**API Surface:**

- `filestore-servlet/src/main/java/hu/blackbelt/osgi/filestore/servlet/JakartaUploadContext.java: @Override`

- `filestore-servlet/src/main/java/hu/blackbelt/osgi/filestore/servlet/JakartaUploadContext.java: public String getCharacterEncoding()`

- `filestore-servlet/src/main/java/hu/blackbelt/osgi/filestore/servlet/JakartaUploadContext.java: @Override`

- `filestore-servlet/src/main/java/hu/blackbelt/osgi/filestore/servlet/JakartaUploadContext.java: public String getContentType()`

- `filestore-servlet/src/main/java/hu/blackbelt/osgi/filestore/servlet/JakartaUploadContext.java: @Override`

- `filestore-servlet/src/main/java/hu/blackbelt/osgi/filestore/servlet/JakartaUploadContext.java: public int getContentLength()`

- `filestore-servlet/src/main/java/hu/blackbelt/osgi/filestore/servlet/JakartaUploadContext.java: @Override`

- `filestore-servlet/src/main/java/hu/blackbelt/osgi/filestore/servlet/JakartaUploadContext.java: public long contentLength()`

- `filestore-servlet/src/main/java/hu/blackbelt/osgi/filestore/servlet/JakartaUploadContext.java: @Override`

- `filestore-servlet/src/main/java/hu/blackbelt/osgi/filestore/servlet/JakartaUploadContext.java: public InputStream getInputStream() throws IOException`

- `filestore-servlet/src/test/java/hu/blackbelt/osgi/filestore/servlet/MultipartLimitsTest.java: @Override`

- `filestore-servlet/src/test/java/hu/blackbelt/osgi/filestore/servlet/MultipartLimitsTest.java: public boolean isFinished()`

- `filestore-servlet/src/test/java/hu/blackbelt/osgi/filestore/servlet/MultipartLimitsTest.java: @Override`

- `filestore-servlet/src/test/java/hu/blackbelt/osgi/filestore/servlet/MultipartLimitsTest.java: public boolean isReady()`

- `filestore-servlet/src/test/java/hu/blackbelt/osgi/filestore/servlet/MultipartLimitsTest.java: @Override`

- `filestore-servlet/src/test/java/hu/blackbelt/osgi/filestore/servlet/MultipartLimitsTest.java: public void setReadListener(final ReadListener listener)`


**Files changed:** 25

- `AGENTS.md`

- `filestore-itest/pom.xml`

- `.../osgi/filestore/itest/FilestoreTest.java`

- `filestore-servlet/pom.xml`

- `.../hu/blackbelt/osgi/filestore/servlet/AGENTS.md`

- `.../filestore/servlet/AbstractUploadListener.java`

- `.../osgi/filestore/servlet/DownloadServlet.java`

- `.../filestore/servlet/JakartaUploadContext.java`

- `.../osgi/filestore/servlet/UploadAction.java`

- `.../osgi/filestore/servlet/UploadListener.java`

- `.../osgi/filestore/servlet/UploadServlet.java`

- `.../osgi/filestore/servlet/UploadUtils.java`

- `.../filestore/servlet/utils/CorsProcessor.java`

- `.../osgi/filestore/servlet/BlankTokenTest.java`

- `.../filestore/servlet/MultipartLimitsTest.java`

- `.../servlet/ServletConfigurationWarningTest.java`

- `.../osgi/filestore/servlet/WithoutOsgiTest.java`

- `.../filestore/servlet/utils/CorsProcessorTest.java`

- `llms.txt`

- `.../changes/karaf45-jakarta-runtime/.openspec.yaml`


### judo-meta-asm


**Files changed:** 10

- `.github/CIFLOW.md`

- `AGENTS.md`

- `.../changes/karaf45-jakarta-runtime/.openspec.yaml`

- `openspec/changes/karaf45-jakarta-runtime/design.md`

- `.../changes/karaf45-jakarta-runtime/proposal.md`

- `openspec/changes/karaf45-jakarta-runtime/tasks.md`

- `openspec/project.md`

- `osgi-itest/src/test/resources/AGENTS.md`

- `osgi-itest/src/test/resources/test-features.xml`

- `pom.xml`


### judo-meta-esm


**Files changed:** 10

- `AGENTS.md`

- `.../changes/karaf45-jakarta-runtime/.openspec.yaml`

- `openspec/changes/karaf45-jakarta-runtime/design.md`

- `.../changes/karaf45-jakarta-runtime/proposal.md`

- `.../specs/esm-osgi-runtime/spec.md`

- `openspec/changes/karaf45-jakarta-runtime/tasks.md`

- `openspec/project.md`

- `osgi-itest/src/test/resources/AGENTS.md`

- `osgi-itest/src/test/resources/test-features.xml`

- `pom.xml`


### judo-meta-jcl


**Files changed:** 8

- `AGENTS.md`

- `.../changes/karaf45-jakarta-runtime/.openspec.yaml`

- `openspec/changes/karaf45-jakarta-runtime/design.md`

- `.../changes/karaf45-jakarta-runtime/proposal.md`

- `.../specs/osgi-itest/spec.md`

- `openspec/changes/karaf45-jakarta-runtime/tasks.md`

- `osgi-itest/src/test/resources/test-features.xml`

- `pom.xml`


### judo-meta-keycloak


**Files changed:** 11

- `AGENTS.md`

- `README.md`

- `llms.txt`

- `.../changes/karaf45-jakarta-runtime/.openspec.yaml`

- `openspec/changes/karaf45-jakarta-runtime/design.md`

- `.../changes/karaf45-jakarta-runtime/proposal.md`

- `openspec/changes/karaf45-jakarta-runtime/tasks.md`

- `openspec/project.md`

- `osgi-itest/src/test/resources/AGENTS.md`

- `osgi-itest/src/test/resources/test-features.xml`

- `pom.xml`


### judo-meta-liquibase


**Files changed:** 9

- `AGENTS.md`

- `.../changes/karaf45-jakarta-runtime/.openspec.yaml`

- `openspec/changes/karaf45-jakarta-runtime/design.md`

- `.../changes/karaf45-jakarta-runtime/proposal.md`

- `openspec/changes/karaf45-jakarta-runtime/tasks.md`

- `openspec/project.md`

- `osgi-itest/pom.xml`

- `osgi-itest/src/test/resources/test-features.xml`

- `pom.xml`


### judo-meta-measure


**Files changed:** 12

- `AGENTS.md`

- `model-test/src/test/resources/AGENTS.md`

- `model-test/src/test/resources/test-features.xml`

- `.../changes/karaf45-jakarta-runtime/.openspec.yaml`

- `openspec/changes/karaf45-jakarta-runtime/design.md`

- `.../changes/karaf45-jakarta-runtime/proposal.md`

- `.../specs/measure-osgi/spec.md`

- `openspec/changes/karaf45-jakarta-runtime/tasks.md`

- `openspec/project.md`

- `osgi-itest/pom.xml`

- `osgi-itest/src/test/resources/test-features.xml`

- `pom.xml`


### judo-meta-psm


**Files changed:** 8

- `.../changes/karaf45-jakarta-runtime/.openspec.yaml`

- `openspec/changes/karaf45-jakarta-runtime/design.md`

- `.../changes/karaf45-jakarta-runtime/proposal.md`

- `openspec/changes/karaf45-jakarta-runtime/tasks.md`

- `osgi-itest/pom.xml`

- `osgi-itest/src/test/resources/AGENTS.md`

- `osgi-itest/src/test/resources/test-features.xml`

- `pom.xml`


### judo-meta-query


**Files changed:** 11

- `AGENTS.md`

- `CONTRIBUTING.md`

- `.../changes/karaf45-jakarta-runtime/.openspec.yaml`

- `openspec/changes/karaf45-jakarta-runtime/design.md`

- `.../changes/karaf45-jakarta-runtime/proposal.md`

- `.../specs/osgi-bundle/spec.md`

- `openspec/changes/karaf45-jakarta-runtime/tasks.md`

- `openspec/project.md`

- `osgi-itest/src/test/resources/AGENTS.md`

- `osgi-itest/src/test/resources/test-features.xml`

- `pom.xml`


### judo-meta-rdbms


**Files changed:** 8

- `AGENTS.md`

- `.../changes/karaf45-jakarta-runtime/.openspec.yaml`

- `openspec/changes/karaf45-jakarta-runtime/design.md`

- `.../changes/karaf45-jakarta-runtime/proposal.md`

- `openspec/changes/karaf45-jakarta-runtime/tasks.md`

- `openspec/project.md`

- `osgi-itest/src/test/resources/test-features.xml`

- `pom.xml`


### judo-meta-ui


**Files changed:** 11

- `AGENTS.md`

- `README.md`

- `llms.txt`

- `.../changes/karaf45-jakarta-runtime/.openspec.yaml`

- `openspec/changes/karaf45-jakarta-runtime/design.md`

- `.../changes/karaf45-jakarta-runtime/proposal.md`

- `.../specs/osgi-itest/spec.md`

- `.../specs/runtime/osgi-and-cli/spec.md`

- `openspec/changes/karaf45-jakarta-runtime/tasks.md`

- `osgi-itest/src/test/resources/test-features.xml`

- `pom.xml`


### judo-meta-expression

**API Surface:**

- `osgi-itest/src/test/java/hu/blackbelt/judo/meta/expression/osgi/itest/KarafFeatureProvider.java: public static final String KARAF_VERSION = "4.5.1"`


**Files changed:** 10

- `AGENTS.md`

- `.../changes/karaf45-jakarta-runtime/.openspec.yaml`

- `openspec/changes/karaf45-jakarta-runtime/design.md`

- `.../changes/karaf45-jakarta-runtime/proposal.md`

- `.../karaf45-jakarta-runtime/specs/osgi/spec.md`

- `openspec/changes/karaf45-jakarta-runtime/tasks.md`

- `.../osgi/itest/KarafFeatureProvider.java`

- `osgi-itest/src/test/resources/AGENTS.md`

- `osgi-itest/src/test/resources/test-features.xml`

- `pom.xml`


### judo-meta-expression-asm

**API Surface:**

- `osgi-itest/src/test/java/hu/blackbelt/judo/meta/expression/asm/osgi/itest/KarafFeatureProvider.java: public static final String KARAF_VERSION = "4.5.1"`


**Files changed:** 9

- `AGENTS.md`

- `.../changes/karaf45-jakarta-runtime/.openspec.yaml`

- `openspec/changes/karaf45-jakarta-runtime/design.md`

- `.../changes/karaf45-jakarta-runtime/proposal.md`

- `openspec/changes/karaf45-jakarta-runtime/tasks.md`

- `.../asm/osgi/itest/KarafFeatureProvider.java`

- `osgi-itest/src/test/resources/AGENTS.md`

- `osgi-itest/src/test/resources/test-features.xml`

- `pom.xml`


### judo-meta-expression-esm

**API Surface:**

- `osgi-itest/src/test/java/hu/blackbelt/judo/meta/expression/esm/osgi/itest/KarafFeatureProvider.java: public static final String KARAF_VERSION = "4.5.1"`


**Files changed:** 10

- `AGENTS.md`

- `.../changes/karaf45-jakarta-runtime/.openspec.yaml`

- `openspec/changes/karaf45-jakarta-runtime/design.md`

- `.../changes/karaf45-jakarta-runtime/proposal.md`

- `.../specs/osgi-itest/spec.md`

- `openspec/changes/karaf45-jakarta-runtime/tasks.md`

- `openspec/project.md`

- `.../esm/osgi/itest/KarafFeatureProvider.java`

- `osgi-itest/src/test/resources/test-features.xml`

- `pom.xml`


### judo-meta-expression-psm

**API Surface:**

- `osgi-itest/src/test/java/hu/blackbelt/judo/meta/expression/psm/osgi/itest/KarafFeatureProvider.java: public static final String KARAF_VERSION = "4.5.1"`


**Files changed:** 12

- `AGENTS.md`

- `README.md`

- `llms.txt`

- `.../changes/karaf45-jakarta-runtime/.openspec.yaml`

- `openspec/changes/karaf45-jakarta-runtime/design.md`

- `.../changes/karaf45-jakarta-runtime/proposal.md`

- `.../specs/osgi-itest/spec.md`

- `openspec/changes/karaf45-jakarta-runtime/tasks.md`

- `openspec/project.md`

- `.../psm/osgi/itest/KarafFeatureProvider.java`

- `osgi-itest/src/test/resources/test-features.xml`

- `pom.xml`


### judo-psm-generator-jaxrs


**Files changed:** 19

- `AGENTS.md`

- `README.md`

- `.../main/resources/rest/api/rest.service.java.hbs`

- `.../rest/api/rest.service.operation.fragment.hbs`

- `.../rest/guice/guice-rest-provider.java.hbs`

- `.../rest/impl/application.config.impl.java.hbs`

- `.../resources/rest/impl/rest.service.impl.java.hbs`

- `.../main/resources/rest/impl/rest.utils.java.hbs`

- `.../rest/osgi/application.config.osgi.java.hbs`

- `judo-psm-generator-jaxrs-test/pom.xml`

- `.../generator/psm/jaxrs/test/CacheControlTest.java`

- `.../changes/karaf45-jakarta-runtime/.openspec.yaml`

- `openspec/changes/karaf45-jakarta-runtime/design.md`

- `.../changes/karaf45-jakarta-runtime/proposal.md`

- `.../karaf45-jakarta-runtime/specs/api/spec.md`

- `.../karaf45-jakarta-runtime/specs/guice/spec.md`

- `.../karaf45-jakarta-runtime/specs/osgi/spec.md`

- `openspec/changes/karaf45-jakarta-runtime/tasks.md`

- `pom.xml`


### judo-meta-script

**API Surface:**

- `osgi-itest/src/test/java/hu/blackbelt/judo/meta/script/osgi/itest/KarafFeatureProvider.java: public static final String KARAF_VERSION = "4.5.1"`


**Files changed:** 10

- `AGENTS.md`

- `README.md`

- `.../changes/karaf45-jakarta-runtime/.openspec.yaml`

- `openspec/changes/karaf45-jakarta-runtime/design.md`

- `.../changes/karaf45-jakarta-runtime/proposal.md`

- `.../specs/osgi-itest/spec.md`

- `openspec/changes/karaf45-jakarta-runtime/tasks.md`

- `.../script/osgi/itest/KarafFeatureProvider.java`

- `osgi-itest/src/test/resources/test-features.xml`

- `pom.xml`


### judo-rdbms-schema


**Files changed:** 7

- `.../testupdateaction-backend/pom.xml`

- `.../judo/rdbms/schema/test/fixtures/AGENTS.md`

- `.../test/fixtures/RdbmsDatasourceFixture.java`

- `.../changes/karaf45-jakarta-runtime/.openspec.yaml`

- `openspec/changes/karaf45-jakarta-runtime/design.md`

- `.../changes/karaf45-jakarta-runtime/proposal.md`

- `openspec/changes/karaf45-jakarta-runtime/tasks.md`


### judo-tatami-client


**Files changed:** 7

- `AGENTS.md`

- `.../pom.xml`

- `.../changes/karaf45-jakarta-runtime/.openspec.yaml`

- `openspec/changes/karaf45-jakarta-runtime/design.md`

- `.../changes/karaf45-jakarta-runtime/proposal.md`

- `openspec/changes/karaf45-jakarta-runtime/tasks.md`

- `pom.xml`


### judo-runtime-core

**API Surface:**

- `judo-runtime-core-guice-cxf/src/main/java/hu/blackbelt/judo/runtime/core/jaxrs/cxf/server/guice/providers/JacksonJaxbJsonProviderProvider.java: public class JacksonJaxbJsonProviderProvider implements Provider<JacksonXmlBindJsonProvider>`

- `judo-runtime-core-guice-cxf/src/main/java/hu/blackbelt/judo/runtime/core/jaxrs/cxf/server/guice/providers/JacksonJaxbJsonProviderProvider.java: public JacksonXmlBindJsonProvider get()`


**Files changed:** 59

- `AGENTS.md`

- `README.md`

- `judo-runtime-core-dao-rdbms-liquibase/pom.xml`

- `judo-runtime-core-guice-cxf/agent-docs/README.md`

- `judo-runtime-core-guice-cxf/pom.xml`

- `.../jaxrs/cxf/server/guice/providers/AGENTS.md`

- `.../guice/providers/CxfJaxrsServerProvider.java`

- `.../providers/JacksonJaxbJsonProviderProvider.java`

- `.../judo/runtime/core/guice/CalcApplication.java`

- `.../judo/runtime/core/guice/CalcModule.java`

- `.../judo/runtime/core/guice/CalcService.java`

- `.../core/guice/JudoCxfModuleProvidersTest.java`

- `judo-runtime-core-guice-filestore/pom.xml`

- `.../judo/runtime/core/filestore/guice/AGENTS.md`

- `.../core/filestore/guice/FileStoreServlets.java`

- `judo-runtime-core-guice-jetty/pom.xml`

- `.../runtime/core/jetty/guice/JettyContainer.java`

- `.../core/jetty/guice/JettyContainer.java.AGENTS.md`

- `.../jetty/guice/JettyContainerLifecycleTest.java`

- `judo-runtime-core-guice-keycloak/pom.xml`


### judo-tatami


**Files changed:** 13

- `AGENTS.md`

- `judo-tatami-karaf-features/pom.xml`

- `.../src/main/feature/feature.xml`

- `judo-tatami-osgi-itest/AGENTS.md`

- `.../osgi/itest/TransformationModeKarafITest.java`

- `.../src/test/resources/test-features.xml`

- `llms.txt`

- `.../changes/karaf45-jakarta-runtime/.openspec.yaml`

- `openspec/changes/karaf45-jakarta-runtime/design.md`

- `.../changes/karaf45-jakarta-runtime/proposal.md`

- `.../specs/karaf-features/spec.md`

- `openspec/changes/karaf45-jakarta-runtime/tasks.md`

- `pom.xml`


### judo-platform

**API Surface:**

- `judo-platform-itest/src/test/java/hu/blackbelt/runtime/judo/platform/itest/start/PlatformStartKarafTest.java: public class PlatformStartKarafTest`

- `judo-platform-itest/src/test/java/hu/blackbelt/runtime/judo/platform/itest/start/PlatformStartKarafTest.java: public void t01_everyBundleIsResolvedAndStarted() throws Exception`

- `judo-platform-itest/src/test/java/hu/blackbelt/runtime/judo/platform/itest/start/PlatformStartKarafTest.java: public void t02_mandatoryComponentsAreActive() throws Exception`

- `judo-platform-itest/src/test/java/hu/blackbelt/runtime/judo/platform/itest/start/PlatformStartKarafTest.java: public void t03_healthCheckAnswers() throws Exception`

- `judo-platform-services/judo-services-transaction-itest/src/test/java/hu/blackbelt/judo/services/itest/KarafFeatureProvider.java: public static final String KARAF_VERSION = "4.5.1"`


**Files changed:** 57

- `AGENTS.md`

- `README.md`

- `.../blackbelt/judo/platform/configuraton/AGENTS.md`

- `.../PlatformTemplatedConfigSetTest.java`

- `.../src/main/resources/pom-template.xml`

- `.../judo/platform/itest/persistence/AGENTS.md`

- `.../persistence/SchemaCompatibilityKarafTest.java`

- `.../runtime/judo/platform/itest/query/AGENTS.md`

- `.../itest/query/PersistedQueryModelKarafTest.java`

- `.../runtime/judo/platform/itest/start/AGENTS.md`

- `.../itest/start/PlatformStartKarafTest.java`

- `judo-platform-itest/standalone-integration-test.py`

- `judo-platform-itest/standalone/pom.xml`

- `judo-platform-karaf-features/pom.xml`

- `.../src/main/feature/feature-sdk.xml`

- `.../src/main/feature/feature.xml`

- `.../src/main/feature/feature.xml.AGENTS.md`

- `judo-platform-karaf-offline/pom.xml`

- `judo-platform-northwind-esm-rest/pom.xml`

- `judo-platform-northwind-psm-rest/pom.xml`


### judo-jsl-fullstack-karaf-project-template


**Files changed:** 14

- `AGENTS.md`

- `.../AGENTS.md`

- `.../src/main/resources/karaf-features/pom.xml.hbs`

- `.../src/main/resources/karaf-offline/pom.xml.hbs`

- `.../src/main/resources/pom.xml.hbs`

- `.../src/main/resources/rest/pom.xml.hbs`

- `.../AGENTS.md`

- `.../karaf/project/test/JakartaRuntimeTest.java`

- `.../changes/karaf45-jakarta-runtime/.openspec.yaml`

- `openspec/changes/karaf45-jakarta-runtime/design.md`

- `.../changes/karaf45-jakarta-runtime/proposal.md`

- `.../specs/application-templates/spec.md`

- `openspec/changes/karaf45-jakarta-runtime/tasks.md`

- `pom.xml`



## Module: judo-runtime-core-esm-itest

### Module Architecture (from AGENTS.md)

# judo-runtime-core-esm-itest — module agent doctrine

## Module purpose

`judo-runtime-core-esm-itest` is the estate's end-to-end proof that a JUDO model
actually becomes a working database application: each test builds an ESM model
in-memory with the `judo-meta-esm` fluent builders, drives the **real**
transformation chain ESM → PSM → ASM + RDBMS via judo-tatami, generates a
Liquibase changelog from the RDBMS model, applies that changelog to a **live SQL
database**, then exercises the generated schema through the production
`DAO`/`Dispatcher`/`Query` APIs wired by Google Guice — and asserts on the
payloads that come back. Nothing is mocked below the model layer; the SQL that
runs is the SQL a deployed JUDO application would run.

Artifact: `hu.blackbelt.judo.runtime:judo-runtime-core-esm-itest`, Java 21,
built with the bundled Maven wrapper. It ships no production code — the classes
under `src/main/java` are the reusable test harness (fixtures + JUnit 5
extensions), published so sibling runtime projects can reuse them.

**What infrastructure the tests need.** The default dialect is `hsqldb`, an
in-memory database requiring nothing external — that path runs on a bare JDK.
Selecting `-Ddialect=postgresql` switches `JudoDatasourceFixture` to a
TestContainers-managed container and therefore **requires a running Docker
daemon**; `-Dcontainer=yugabytedb` swaps in the distributed
PostgreSQL-compatible YugabyteDB image instead. The PostgreSQL image is not
stock: the `postgresql-docker-build` profile (auto-activated by
`-Ddialect=postgresql`) builds `blackbelt-hu-postgresql:latest` from the
module's own `Dockerfile` before tests start, and the container is launched with
`TZ`/`PGTZ` set from `-Dtz` so timezone-sensitive temporal assertions are
reproducible. Atomikos supplies JTA transaction management; Spring JDBC/TX
supplies the `DataSourceTransactionManager`.

**What a failure here actually indicates.** A red test in this module is almost
never a bug in this module. Because the full pipeline runs per test, a failure
localizes to one of: a tatami transformation regression (ESM→PSM, PSM→ASM,
ASM→RDBMS), a wrong Liquibase changelog / generated DDL, a defect in
`judo-runtime-core`'s DAO, query-builder or expression evaluation, or a
dialect-specific divergence (something that passes on HSQLDB and fails on
PostgreSQL is a SQL-generation portability bug, not a test bug). Read the
failing SQL and the generated schema before touching the assertion.

## Reactor map

`pom.xml` declares **no `<modules>`** — this is a single-module (non-aggregator)
reactor.

<modules>
  (none — single-module test reactor)
</modules>

What this one POM contributes beyond a plain test build:

- **`judo-runtime-core-dependencies` BOM import** — pins the whole runtime /
  tatami / meta-model dependency set so tests compile against one coherent
  estate version.
- **`build-helper-maven-plugin`** (`add-source`, `add-test-source`) — folds the
  generated source roots into the compile and test-compile paths.
- **`judo-psm-generator-maven-plugin`** (`execute-psm-sdk-generation`, bound to
  `generate-test-sources`) — generates the PSM SDK (api / operation / impl /
  osgi / internal-wrapper flavours, with optional types and payload validator)
  from the published `northwind-psm.model` into
  `target/generated-test-sources`, so the SDK generator itself is exercised by
  every build.
- **`maven-surefire-plugin`** — forces `-Dfile.encoding=UTF-8` and the Java 21
  `--add-opens java.base/{java.lang,java.util,java.time}=ALL-UNNAMED` flags
  needed by the reflective fixture wiring; `trimStackTrace` is off so failures
  carry full traces. It runs the suite **twice** (persisted-query-model, TP-28):
  `default-test` in query model mode `build`, and the execution `query-model-load`
  with `judo.queryModel.mode=load` (strict restore from the saved
  `<name>-query.model`; reports in `target/surefire-reports-query-model-load`).
  `-DskipQueryModelLoadRun=true` leaves out the second run; a single mode:
  `-Djudo.queryModel.mode=<mode> -DskipQueryModelLoadRun=true`.
- **`flatten-maven-plugin`** — resolves `${revision}` into the deployed POM.
- **`jacoco-maven-plugin`** / **`sonar-maven-plugin`** — coverage and static
  analysis; `lombok-maven-plugin` and `maven-javadoc-plugin` complete the
  release-artifact set.

## Architecture pointers

**Test harness (`src/main/java/.../dao/rdbms/fixture`).** `JudoRuntimeFixture`
is the centre: its `init(model, datasourceFixture)` runs the transformation
workflow, keeps the `LiquibaseModel` and the `Asm2RdbmsTransformationTrace`, and
builds the Guice `Injector` that hands tests their `DAO`. The ESM→PSM step uses the ETL entry `hu.blackbelt.judo.tatami.esm2psm.etl.Esm2Psm` (also `dispatcher/RequestConverterTest`), so the pom depends on add-on `judo-tatami-esm2psm-etl` (`${judo-tatami-version}`); core `judo-tatami-esm2psm` alone is Zeta-only. See change: split-etl-artifacts. `JudoRuntimeExtension`
is the JUnit 5 `ParameterResolver` + `BeforeEachCallback` that injects it into
test methods. `JudoDatasourceFixture` owns the JDBC `DataSource` lifecycle and
reads the `dialect` / `container` / `tz` system properties; it is exposed either
as a shared singleton (`JudoDatasourceSingletonExtension`) or per test class
(`JudoDatasourceByClassExtension`). `YugabytedbSQLContainer` is the
TestContainers binding for YugabyteDB, and a composite classloader supports
loading dynamically generated code. The fixture obtains its `QueryFactory`
through `QueryModelLoadOrBuild` (`judo.queryModel.mode` / `setQueryModelMode`:
`build` default, strict `load` forces the save-and-reload path); see
`fixture/AGENTS.md`. See change: persisted-query-model.

**Test suites (`src/test/java`).** Roughly 75 test classes. The bulk sit under
`dao/rdbms/` and cover CRUD, relations, containment, inheritance, filtering,
pagination, ordering, defaults, cardinality, optimistic locking, casting,
measures, temporal types, sequences, sets, ranges and masks; `dao/rdbms/script/`
covers script evaluation (decimal division, escaped characters, fully-qualified
names, statistics, transient features, unset, whitespace); `dao/rdbms/rdbms/`
covers the RDBMS resolver and `dao/rdbms/custom/` custom type converters;
`dispatcher/` covers HTTP request conversion; `tatami/asm2query/` covers the transfer-object binding collector and relation binding (moved from `runtime/core/expression/`); `query/` covers the query factory and
recursive composition.

**Model & metamodel stack.** Eclipse EMF/Ecore carries the ESM, PSM, ASM and
RDBMS metamodels; judo-tatami performs the transformations; Epsilon Runtime
performs model validation (opt-in, see build commands); Liquibase generates and
applies the schema. Test-side tooling is JUnit Jupiter 5 + Hamcrest + Mockito +
TestContainers; Lombok reduces boilerplate.

## Build commands

Use the bundled Maven wrapper (`./mvnw`), never a repo-root `mvn`.

```bash
# Full build + test with HSQLDB (default)
./mvnw clean install

# Build without tests
./mvnw clean install -DskipTests

# Run all tests
./mvnw clean test

# Test with PostgreSQL (requires Docker)
./mvnw clean test -Ddialect=postgresql

# Test with YugabyteDB
./mvnw clean test -Ddialect=postgresql -Dcontainer=yugabytedb

# Test with timezone alignment
./mvnw clean install -Ddialect=postgresql -Dtz=Europe/Budapest -Duser.timezone="Europe/Budapest"

# Run a single test class
./mvnw test -Dtest=FilterTest

# Run a single test method
./mvnw test -Dtest=FilterTest#testMethodName

# Enable jOOQ
./mvnw clean test -DjooqEnabled

# Enable model validation
./mvnw clean test -DvalidateModels=true

# Code coverage report
./mvnw clean test jacoco:report
# Report at: target/site/jacoco/index.html
```

### Maven profiles

| Profile | Purpose |
|---------|---------|
| `sign-artifacts` | GPG-sign artifacts for release |
| `release-dummy` | Dummy distribution repository for testing |
| `release-judong` | Deploy to JudoNG Nexus repository |
| `release-central` | Deploy to Maven Central (OSSRH) |
| `coverage` | Enable JaCoCo code coverage instrumentation |
| `generate-github-asciidoc-diagrams` | Generate diagram images for documentation |
| `update-source-code-license` | Update license headers in all source files |
| `postgresql-docker-build` | Auto-activates on `-Ddialect=postgresql`; builds the `blackbelt-hu-postgresql:latest` image from the module `Dockerfile` via `docker-maven-plugin` before tests. Also used in CI to run fresh PostgreSQL container tests after the main HSQLDB build. |

Build configuration lives in the module POM (dependencies, plugins, profiles,
version properties). Logging during tests is driven by the root
`logback-test.xml`, overridable through the `logback-test-config` property that
Surefire passes as `logback.configurationFile`; a test-scoped `logback.xml`
sits under `src/test/resources`. The `Dockerfile` at the module root is the
build context for the custom PostgreSQL image described above. CI lives in
`.github/workflows` — the main build/test/deploy/tag workflow, a manual release
workflow, and auto-merge for release PRs.

## Development environment

**Required:**
- Java 21 JDK
- Maven 3.9.4+ (or use `./mvnw`)
- Docker (for PostgreSQL/YugabyteDB tests)

**Recommended IDE settings:**
- Disable Java auto-format (project does not enforce a formatter)
- Disable organize imports on save
- Disable auto-build (use Maven explicitly)
- See `.vscode/settings.json` and `.zed/settings.json` for preconfigured settings

## Git workflow

- **Main branch:** `develop`
- **Release branches:** `release/*`
- **Production:** `master`
- **Feature branches:** `feature/JNG-NNN_summary`
- **Versioning:** `${revision}` property, default `1.0.0-SNAPSHOT`
- **CI versioning:** `major.minor.qualifier.timestamp_commitId_branchName` on develop
- **Rule:** Every commit must reference a JIRA ticket (`JNG-xxx`)

## Code instructions

1. First think through the problem, read the codebase for relevant files.
2. Before you make any major changes, check in with me and I will verify the plan.
3. Please every step of the way just give me a high level explanation of what changes you made.
4. Make every task and code change you do as simple as possible. We want to avoid making any massive or complex changes. Every change should impact as little code as possible. Everything is about simplicity.
5. Maintain a documentation file that describes how the architecture of the app works inside and out.
6. Never speculate about code you have not opened. If the user references a specific file, you MUST read the file before answering. Make sure to investigate and read relevant files BEFORE answering questions about the codebase. Never make any claims about code before investigating unless you are certain of the correct answer - give grounded and hallucination-free answers.
7. For implementation use TDD (Test-Driven Development): write or update tests first to define the expected behaviour, verify they fail, then write the minimal implementation to make them pass.
8. Use DRY (Don't Repeat Yourself): extract reusable logic into separate classes, utilities, or components. If the same pattern appears in multiple places, refactor it into a shared helper.

## Important notes

1. This is a **test-only project** — the main source (`src/main/java`) contains test infrastructure, not production code.
2. `JudoRuntimeFixture` runs the **full JUDO transformation pipeline** for each test — this is computationally expensive, so tests are slower than typical unit tests.
3. HSQLDB tests require no external dependencies; PostgreSQL tests require a running Docker daemon.
4. The `@AfterEach` teardown calling `runtimeFixture.dropDatabase()` is essential — omitting it causes test pollution.
5. Models are built programmatically using fluent builders from `judo-meta-esm` — there are no `.esm` model files.
6. The Surefire plugin is configured with `--add-opens` flags for Java 21 module system compatibility.
7. JaCoCo coverage reports aggregate at the `judo-runtime-core-tests-aggregator` level (sibling project).
8. The `postgresql-docker-build` profile is used in CI to run fresh PostgreSQL container tests after the main HSQLDB build.

## Project facts

- **Repository:** BlackBeltTechnology/judo-runtime-core-esm-itest
- **License:** Eclipse Public License 2.0 (EPL-2.0) / GPL 2.0 with Classpath Exception
- **Java version:** 21
- **Build system:** Maven 3.9.4+ with Maven Wrapper (`./mvnw`)

## Related documentation

- [README.md](README.md) — project overview with architecture diagrams
- [CONTRIBUTING.md](CONTRIBUTING.md) — contribution guide
- [.github/CIFLOW.md](.github/CIFLOW.md) — CI/CD workflow documentation with Mermaid diagrams
- [judo-community CONTRIBUTING](https://github.com/BlackBeltTechnology/judo-community/blob/develop/CONTRIBUTING.adoc) — parent project contribution guide

<!-- dox-doctrine -->
## Documentation Update Protocol (WRITE discipline)

Per-directory `AGENTS.md` files form a tree. Each directory `AGENTS.md` is the
per-file record for the files in that directory. This module-root `AGENTS.md`
holds doctrine + architecture pointers only — never a per-file index.

**Keep the root lean.** This file loads into every agent turn — every byte costs
tokens on every turn. A verbose root file buries the rules the model must follow
(signal dilution) and measurably degrades adherence; a lean file keeps doctrine
salient. Default assumption: your update does NOT belong in the root — route it
by the table below.

**Route every doc update by kind:**

| Kind of update | Goes in |
|---|---|
| New file in a directory, or its per-file detail / change history | Nearest directory `AGENTS.md`. Add a `` | `<basename>` | <purpose> | `` row, path-alphabetical. |
| Data flow, protocol, architecture rationale | `docs/architecture.md` or a `docs/<topic>.md` |
| End-user / developer setup | `README.md` |
| Cross-cutting rule every agent needs every turn (rare) | this module-root `AGENTS.md` |

**Read before editing (chain walk).** Before editing a file, read the nearest
`AGENTS.md` chain root→leaf so you know the file's recorded purpose, contracts,
and change history. Do not edit blind.

**Update after editing (closeout pass).** After changing a file, update its row
in the nearest directory `AGENTS.md`: find the file's row, update its purpose in
place; if absent, add it in path-alphabetical order. New directory → scaffold
its `AGENTS.md`. One row per file. The purpose carries a one-line summary, key
exported symbols, contracts/invariants, and `See change: <id>` history.

**Row style (caveman).** Short declarative fragments. Drop articles. Subject →
verb → object, present tense. One fact per row. Prefer concrete tokens (paths,
symbols, env vars) over prose. Keep identifiers verbatim.

**Size rule — split an over-large directory `AGENTS.md` file-based.** pi
auto-injects a directory `AGENTS.md` on every turn when cwd sits at/below it, so
an over-large directory `AGENTS.md` is not supported. Split it file-based: a row
exceeding the length threshold promotes to a per-file `<File>.AGENTS.md`
sidecar carrying that file's full detail (including every `See change:`). The
sidecar is pull-only — its name is not `AGENTS.md`, so pi never auto-injects it
— yet it stays search-indexed (`agents` doc_type). The directory `AGENTS.md`
keeps a one-line summary plus a `→ see `<File>.AGENTS.md`` pointer. Rows within
the threshold stay verbatim (lossless).

## Finding docs (READ discipline)

`kb_*` tools are faster and cheaper than raw search — they return a one-line
purpose + key exports per file, not raw bytes. **This fires on the ACTION, not
the intent** — before you `grep`/`rg` for a symbol, `cat`/read a file to learn
what it does, or chase an import, the kb call goes first. It fires **even
mid-task when you already know the file**; knowing the file does not exempt you.
When your reflex is the left column, run the right column instead:

| You're about to… | Do this FIRST instead |
|---|---|
| `grep -rn "SymbolName" src/` — find where a fn / type / const lives | `kb_search --doc-type agents "SymbolName"` — tree indexes key exports per file |
| `grep -rn "feature\|topic" src/` — how does X work / where's X handled | `kb_search "feature topic"` |
| `cat` / read a file just to learn its purpose before editing | `kb agents <path>` — one-line purpose + exports + change history |
| chase imports / callers across files | `kb_neighbors <path\|heading>` |
| read one doc section in full | `kb_get <path> <section>` |

**Fall-through (explicit):** if the kb call returns nothing relevant, `rg` /
source read is allowed — then add the missing directory `AGENTS.md` row per the
WRITE discipline. kb does NOT replace grep; it goes first.


## Design

## Context

The largest and riskiest step of the Java 25 work. It is done on Java 21, so that it can be released and used on its own.

## Goals / Non-Goals

**Goals:** the same application behaviour on Karaf 4.5, proven by the same tests.
**Non-Goals:** supporting `javax` and `jakarta` applications in one container.

## Decisions

**D1 One coordinated branch.** All modules move on one feature branch in rank order. Merging half of it would leave `develop` without a working platform. Pull requests merge upstream first, in one session.

**D2 Mechanical conversion first.** One commit per module contains only the scripted package change. Manual fixes follow in separate commits, so that reviewers can skip the first one. The script is `convert-jakarta.py`. Run on all 39 modules on 2026-12-30 it left two places for a manual change, and a second run changed nothing. It also removes the CXF features from `test-features.xml`: the tests of the model modules install them without need, and do not start on Karaf 4.5 with them.

**D3 Convert three APIs only.** `javax.ws.rs`, `javax.servlet` and `javax.xml.bind` become `jakarta`. The trial ran with everything else on `javax`: `annotation`, `inject`, `mail`, `json`, `validation`, `transaction`. OSGi `Import-Package` ranges, SCR descriptors, `feature.xml` files, templates (`*.hbs`) and string literals are converted too.

**D4 Old JAXB for libraries.** A library that needs `javax.xml.bind` gets it from the ServiceMix bundles, as in the trial. docx4j is the known open case (finding F13).

**D5 No maintenance of the old line.** Decided by Robert Csakany on 2026-12-30: no support for the old Karaf, so there are no maintenance branches. Published `javax` releases stay available, but get no fixes. Because of that, `develop` must stay releasable until all pull requests are ready: they are merged together, and the last release before the merge is named in the migration guide. The 16 modules whose published result changes get the next major version. The 20 script-only modules, `judo-meta-jsl`, `java-embedded-compiler` and `judo-tatami-client` change only their tests and keep their version, because a new major version of a model would force everything that uses it to be rebuilt.

**D6 JNG-6488 step 3 comes first.** Guice 6 and Guava 33 change the same Karaf features. JNG-6488 is done.

**D7 One variant.** Only the Jakarta variant is published, no `javax` twin per release. `guice-cxf` and `guice-jetty` move to CXF 4 and Jetty 12 together with the rest, coordinated with `standalone-guice-runtime`, which is developed at the same time.

**D9 What the script alone is enough for.** Tried on JDK 21 with the published versions of the other modules: 20 modules build and pass their tests after the script. In 17 of them the log confirms Karaf 4.5.1. `judo-meta-query` and `mapper` pass, but keep no Karaf log. `judo-rdbms-schema` has no test in Karaf. `osgi-email`, `judo-tatami` and `judo-meta-jsl` need more, see their module tasks.

**D10 CXF features belong to `karaf-features`.** All other feature files for third-party libraries are there. The repository is `mvn:hu.blackbelt.karaf.features/apache-cxf-features/${karaf-features-version}/xml/features`; it replaces `mvn:org.apache.cxf.karaf/apache-cxf/...` and needs `jackson-features` next to it. The feature names stay the same, but only the ones JUDO uses exist.

**D11 Branch versions.** The local build uses the snapshots of the other modules, but CI uses the versions in `pom.xml`. After each group of ranks, the `<name>-version` properties of the next modules are set to the versions published from this branch (`..._feature_JNG_6548_Karaf45Jakarta`). Otherwise their CI runs with the old `develop` versions and fails. The release after the merge replaces them.

**D8 Known start problem.** Starts of Northwind sometimes stall, also on Karaf 4.4 (JNG-6526). A stalled start is repeated and counted, not treated as a failure of this change.

## Risks / Trade-offs

- Spring stays on 5.3, which gets no free updates any more. Spring 6 needs Jakarta transactions, but Pax TransX is still `javax`.
- PostgreSQL, the reference projects, frontends and performance were not part of the trial.
- Missing `Import-Package` changes only show at runtime. Integration tests must start every feature, not only compile.
- 39 modules on one branch drift from `develop`. The branch should be short-lived.

## Batch run

JDK 21. Expect stops: this change is not mechanical everywhere.

