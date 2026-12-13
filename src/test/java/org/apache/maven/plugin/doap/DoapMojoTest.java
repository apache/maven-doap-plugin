/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.apache.maven.plugin.doap;

import javax.inject.Inject;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;

import org.apache.maven.api.plugin.testing.Basedir;
import org.apache.maven.api.plugin.testing.InjectMojo;
import org.apache.maven.api.plugin.testing.MojoParameter;
import org.apache.maven.api.plugin.testing.MojoTest;
import org.apache.maven.execution.MavenSession;
import org.apache.maven.model.io.xpp3.MavenXpp3Reader;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.doap.options.DoapArtifact;
import org.apache.maven.plugin.doap.options.DoapOptions;
import org.apache.maven.plugin.logging.Log;
import org.apache.maven.project.MavenProject;
import org.codehaus.plexus.util.StringUtils;
import org.eclipse.aether.repository.RemoteRepository;
import org.eclipse.aether.repository.RepositoryPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.apache.maven.api.plugin.testing.MojoExtension.getBasedir;
import static org.apache.maven.api.plugin.testing.MojoExtension.getTestFile;
import static org.apache.maven.api.plugin.testing.MojoExtension.getVariableValueFromObject;
import static org.apache.maven.api.plugin.testing.MojoExtension.setVariableValueToObject;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;

/**
 * Test {@link DoapMojo} class.
 *
 * @author <a href="mailto:vincent.siveton@gmail.com">Vincent Siveton</a>
 */
@MojoTest(realRepositorySession = true)
class DoapMojoTest {

    @Inject
    private MavenProject mavenProject;

    @Inject
    private MavenSession session;

    @Inject
    private Log log;

    @BeforeEach
    void setUp() {
        // the harness mocks MavenSession without a project building request; build it as MavenSession does
        lenient()
                .when(session.getProjectBuildingRequest())
                .thenAnswer(invocation -> session.getRequest()
                        .getProjectBuildingRequest()
                        .setRepositorySession(session.getRepositorySession()));
    }

    /**
     * Verify the generation of a pure DOAP file.
     *
     * @throws Exception if any
     */
    @Test
    @InjectMojo(goal = "generate", pom = "doap-configuration-plugin-config.xml")
    @Basedir("/unit/doap-configuration/")
    void testGeneratedDoap(DoapMojo mojo) throws Exception {
        MavenXpp3Reader pomReader = new MavenXpp3Reader();
        try (InputStream in = Files.newInputStream(
                getTestFile("doap-configuration-plugin-config.xml").toPath())) {
            mavenProject.setModel(pomReader.read(in));
        }
        setVariableValueToObject(mojo, "about", mavenProject.getUrl());

        mojo.execute();

        Path doapFile = Paths.get(getBasedir(), "target/doap-configuration.rdf");
        assertTrue(Files.exists(doapFile), "Doap File was not generated!");

        String readed = readFile(doapFile);

        // Validate

        // Pure DOAP
        assertTrue(readed.contains("<rdf:RDF xml:lang=\"en\" xmlns=\"http://usefulinc.com/ns/doap#\" "
                + "xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\" "
                + "xmlns:foaf=\"http://xmlns.com/foaf/0.1/\">"));
        assertTrue(readed.contains("<Project rdf:about=\"" + mavenProject.getUrl() + "\">"));
        assertTrue(readed.contains("<description xml:lang=\"en\">Test the DOAP plugin</description>"));
        assertTrue(readed.contains("<shortdesc xml:lang=\"en\">Test the DOAP plugin</shortdesc>"));
        assertTrue(readed.contains("<homepage rdf:resource=\"" + mavenProject.getUrl() + "\"/>"));
        assertTrue(readed.contains("<category>library</category>"));
        assertTrue(readed.contains("<created>2008-01-01</created>"));
        assertTrue(readed.contains("<name>" + mavenProject.getName() + "</name>"));
        assertTrue(readed.contains("<download-page rdf:resource=\"http://foo.org/download.html\"/>"));
        assertTrue(readed.contains("<programming-language>Java</programming-language>"));
        assertTrue(readed.contains("<bug-database rdf:resource=\"http://jira.codehaus.org/browse/MDOAPTEST\"/>"));
        assertTrue(readed.contains("<license rdf:resource=\"http://www.apache.org/licenses/LICENSE-2.0.txt\"/>"));
        assertTrue(readed.contains("<SVNRepository>"));
        assertTrue(
                readed.contains(
                        "<location rdf:resource=\"http://svn.foo.org/repos/asf/maven/plugins/trunk/maven-doap-plugin/src/test/resources/unit/doap-configuration\"/>"));
        assertTrue(
                readed.contains(
                        "<browse rdf:resource=\"http://svn.foo.org/viewvc/maven/plugins/trunk/maven-doap-plugin/src/test/resources/unit/doap-configuration\"/>"));
        assertTrue(
                readed.contains(
                        "<location rdf:resource=\"https://svn.foo.org/repos/asf/maven/plugins/trunk/maven-doap-plugin/src/test/resources/unit/doap-configuration\"/>"));

        // conf
        assertTrue(readed.contains("<audience>developers</audience>"));
        assertTrue(readed.contains("<blog rdf:resource=\"http://myblog.foo.org\"/>"));
        assertTrue(readed.contains("<implements>JSR-foo</implements>"));
        assertTrue(readed.contains("<language>en</language>"));
        assertTrue(readed.contains("<language>fr</language>"));
        assertTrue(readed.contains("<old-homepage rdf:resource=\"http://old.foo.org\"/>"));
        assertTrue(readed.contains("<os>windows</os>"));
        assertTrue(readed.contains("<os>linux</os>"));
        assertTrue(readed.contains("<os>mac</os>"));
        assertTrue(readed.contains("<platform>java</platform>"));
        assertTrue(readed.contains("<platform>firefox</platform>"));
        assertTrue(readed.contains("<screenshots rdf:resource=\"" + mavenProject.getUrl() + "/screenshots.html\"/>"));
        assertTrue(readed.contains("<service-endpoint rdf:resource=\"http://webservice.foo.org\"/>"));
        assertTrue(readed.contains("<wiki rdf:resource=\"http://wiki.foo.org\"/>"));

        // ASF ext
        assertFalse(readed.contains("<asfext:pmc rdf:resource=\"" + mavenProject.getUrl() + "\"/>"));
        assertFalse(readed.contains("<asfext:name>" + mavenProject.getName() + "</name>"));

        // Developers and Organizations
        assertTrue(readed.contains("<maintainer>"));
        assertTrue(readed.contains("<foaf:Person rdf:nodeID=\"b"));
        assertTrue(readed.contains("<foaf:name>Jane Doe</foaf:name>"));
        assertTrue(readed.contains("<foaf:Organization>"));
        assertTrue(readed.contains("<foaf:homepage rdf:resource=\"http://www.example.org\"/>"));
        assertTrue(readed.contains("<foaf:member rdf:nodeID=\"b"));
    }

    /**
     * @throws Exception if any
     */
    @Test
    @InjectMojo(goal = "generate", pom = "doap-configuration-plugin-config.xml")
    @MojoParameter(name = "lang", value = "foo")
    @Basedir("/unit/doap-configuration/")
    void testLangParameter(DoapMojo mojo) throws Exception {
        try {
            mojo.execute();
            fail("No lang checked");
        } catch (MojoExecutionException ex) {
            assertEquals(
                    "The <doapOptions><lang>foo</lang></doapOptions> parameter is not a valid ISO language.",
                    ex.getMessage());
        }
    }

    /**
     * @throws Exception if any
     */
    @Test
    @InjectMojo(goal = "generate", pom = "doap-configuration-plugin-config.xml")
    @MojoParameter(name = "about", value = "http://foo/about")
    @Basedir("/unit/doap-configuration/")
    void testAboutParameter(DoapMojo mojo) throws Exception {

        mojo.execute();

        Path doapFile = Paths.get(getBasedir(), "target/doap-configuration.rdf");
        assertTrue(Files.exists(doapFile), "Doap File was not generated!");

        String readed = readFile(doapFile);
        assertTrue(readed.contains("<Project rdf:about=\"http://foo/about\">"));
    }

    /**
     * Verify the generation of a DOAP file from an artifact.
     *
     * @throws Exception if any
     */
    @Test
    @InjectMojo(goal = "generate", pom = "doap-configuration-plugin-config.xml")
    @Basedir("/unit/doap-configuration/")
    void testGeneratedDoapArtifact(DoapMojo mojo) throws Exception {
        DoapOptions doapOptions = getVariableValueFromObject(mojo, "doapOptions");
        doapOptions.setDescription("Common Utilities");
        doapOptions.setShortdesc("Common Utilities");
        doapOptions.setDownloadPage("http://plexus.codehaus.org/download-binaries.html");
        setVariableValueToObject(mojo, "doapOptions", doapOptions);

        DoapArtifact artifact = new DoapArtifact();
        artifact.setGroupId("org.codehaus.plexus");
        artifact.setArtifactId("plexus-utils");
        artifact.setVersion("1.5.5");
        setVariableValueToObject(mojo, "artifact", artifact);

        mojo.execute();

        Path doapFile = Paths.get(getBasedir(), "target/doap_plexus-utils.rdf");
        assertTrue(Files.exists(doapFile), "Doap File was not generated!");

        String readed = readFile(doapFile);

        // Validate

        // Pure DOAP
        assertTrue(readed.contains("<rdf:RDF xml:lang=\"en\" xmlns=\"http://usefulinc.com/ns/doap#\" "
                + "xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\" "
                + "xmlns:foaf=\"http://xmlns.com/foaf/0.1/\">"));
        assertTrue(readed.contains("<Project rdf:about=\"http://plexus.codehaus.org/plexus-utils\">"));
        assertTrue(readed.contains("<name>Plexus Common Utilities</name>"));
        assertTrue(readed.contains("<description xml:lang=\"en\">Common Utilities</description>"));
        assertTrue(readed.contains("<shortdesc xml:lang=\"en\">Common Utilities</shortdesc>"));
        assertTrue(readed.contains("<created>2001-01-01</created>"));
        assertTrue(
                readed.contains("<download-page rdf:resource=\"http://plexus.codehaus.org/download-binaries.html\"/>"));
        assertTrue(readed.contains("<programming-language>Java</programming-language>"));
        assertTrue(readed.contains("<bug-database rdf:resource=\"http://jira.codehaus.org/browse/PLXUTILS\"/>"));
        assertTrue(readed.contains("<license rdf:resource=\"http://www.apache.org/licenses/LICENSE-2.0.txt\"/>"));
        assertTrue(readed.contains("<SVNRepository>"));
        assertTrue(readed.contains(
                "<location rdf:resource=\"http://svn.codehaus.org/plexus/plexus-utils/tags/plexus-utils-1.5.5\"/>"));
        assertTrue(
                readed.contains(
                        "<browse rdf:resource=\"http://fisheye.codehaus.org/browse/plexus/plexus-utils/tags/plexus-utils-1.5.5\"/>"));

        // conf
        assertTrue(readed.contains("<audience>developers</audience>"));
        assertTrue(readed.contains("<blog rdf:resource=\"http://myblog.foo.org\"/>"));
        assertTrue(readed.contains("<implements>JSR-foo</implements>"));
        assertTrue(readed.contains("<language>en</language>"));
        assertTrue(readed.contains("<language>fr</language>"));
        assertTrue(readed.contains("<old-homepage rdf:resource=\"http://old.foo.org\"/>"));
        assertTrue(readed.contains("<os>windows</os>"));
        assertTrue(readed.contains("<os>linux</os>"));
        assertTrue(readed.contains("<os>mac</os>"));
        assertTrue(readed.contains("<platform>java</platform>"));
        assertTrue(readed.contains(
                "<screenshots rdf:resource=\"http://plexus.codehaus.org/plexus-utils/screenshots.html\"/>"));
        assertTrue(readed.contains("<service-endpoint rdf:resource=\"http://webservice.foo.org\"/>"));
        assertTrue(readed.contains("<wiki rdf:resource=\"http://wiki.foo.org\"/>"));
    }

    /**
     * Verify the generation of a DOAP file from a minimalist artifact.
     *
     * @throws Exception if any
     */
    @Test
    @InjectMojo(goal = "generate", pom = "doap-configuration-plugin-config.xml")
    @Basedir("/unit/doap-configuration/")
    void testGeneratedDoapArtifactMinimalist(DoapMojo mojo) throws Exception {
        DoapOptions doapOptions = new DoapOptions();
        doapOptions.setName("XStream");
        doapOptions.setDescription("XStream is a simple library to serialize objects to XML and back again.");
        doapOptions.setShortdesc("XML Serializer");
        doapOptions.setHomepage("http://xstream.codehaus.org/");
        doapOptions.setDownloadPage("http://xstream.codehaus.org/download.html");
        doapOptions.setBugDatabase("http://jira.codehaus.org/browse/XSTR");
        doapOptions.setLicense("http://xstream.codehaus.org/license.html");
        doapOptions.setScmDeveloper("http://svn.codehaus.org/xstream/trunk/xstream");
        doapOptions.setMailingList("http://xstream.codehaus.org/list-user.html");
        doapOptions.setCreated("2000-01-01");
        setVariableValueToObject(mojo, "doapOptions", doapOptions);

        DoapArtifact artifact = new DoapArtifact();
        artifact.setGroupId("xstream");
        artifact.setArtifactId("xstream");
        artifact.setVersion("1.1");
        setVariableValueToObject(mojo, "artifact", artifact);

        mojo.execute();

        Path doapFile = Paths.get(getBasedir(), "target/doap_xstream.rdf");
        assertTrue(Files.exists(doapFile), "Doap File was not generated!");

        String readed = readFile(doapFile);

        // Validate

        // Pure DOAP
        assertTrue(readed.contains("<rdf:RDF xml:lang=\"en\" xmlns=\"http://usefulinc.com/ns/doap#\" "
                + "xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\" "
                + "xmlns:foaf=\"http://xmlns.com/foaf/0.1/\">"));
        assertTrue(readed.contains("<Project>"));
        assertTrue(readed.contains("<name>XStream</name>"));
        assertTrue(
                readed.contains(
                        "<description xml:lang=\"en\">XStream is a simple library to serialize objects to XML and back again.</description>"));
        assertTrue(readed.contains("<shortdesc xml:lang=\"en\">XML Serializer</shortdesc>"));
        assertTrue(readed.contains("<created>2000-01-01</created>"));
        assertTrue(readed.contains("<download-page rdf:resource=\"http://xstream.codehaus.org/download.html\"/>"));
        assertTrue(readed.contains("<programming-language>Java</programming-language>"));
        assertTrue(readed.contains("<bug-database rdf:resource=\"http://jira.codehaus.org/browse/XSTR\"/>"));
        assertTrue(readed.contains("<license rdf:resource=\"http://xstream.codehaus.org/license.html\"/>"));
        assertTrue(readed.contains("<Repository>"));
        assertTrue(readed.contains("<location rdf:resource=\"http://svn.codehaus.org/xstream/trunk/xstream\"/>"));
        assertTrue(readed.contains("<mailing-list rdf:resource=\"http://xstream.codehaus.org/list-user.html\"/>"));

        // conf
        assertFalse(readed.contains("<audience>"));
        assertFalse(readed.contains("<blog rdf:resource="));
        assertFalse(readed.contains("<implements>"));
        assertFalse(readed.contains("<language>"));
        assertFalse(readed.contains("<old-homepage rdf:resource="));
        assertFalse(readed.contains("<os>"));
        assertFalse(readed.contains("<platform>"));
        assertFalse(readed.contains("<screenshots rdf:resource="));
        assertFalse(readed.contains("<service-endpoint rdf:resource="));
        assertFalse(readed.contains("<wiki rdf:resource="));
    }

    /**
     * Verify the generation of a DOAP file with ASF extension.
     *
     * @throws Exception if any
     */
    @Test
    @InjectMojo(goal = "generate", pom = "asf-doap-configuration-plugin-config.xml")
    @Basedir("/unit/asf-doap-configuration/")
    void testGeneratedDoapForASF(DoapMojo mojo) throws Exception {
        MavenXpp3Reader pomReader = new MavenXpp3Reader();
        try (InputStream in = Files.newInputStream(
                getTestFile("asf-doap-configuration-plugin-config.xml").toPath())) {
            mavenProject.setModel(pomReader.read(in));
        }
        setVariableValueToObject(mojo, "about", mavenProject.getUrl());

        mojo.execute();

        Path doapFile = Paths.get(getBasedir(), "target/asf-doap-configuration.rdf");
        assertTrue(Files.exists(doapFile), "Doap File was not generated!");

        String readed = readFile(doapFile);

        // Validate

        // ASF DOAP
        assertTrue(readed.contains("<rdf:RDF xml:lang=\"en\" xmlns=\"http://usefulinc.com/ns/doap#\" "
                + "xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\" "
                + "xmlns:foaf=\"http://xmlns.com/foaf/0.1/\" "
                + "xmlns:asfext=\"http://projects.apache.org/ns/asfext#\">"));
        if (mavenProject.getUrl() != null && !mavenProject.getUrl().isEmpty()) {
            assertTrue(readed.contains("<Project rdf:about=\"" + mavenProject.getUrl() + "\">"));
            assertTrue(readed.contains("<homepage rdf:resource=\"" + mavenProject.getUrl() + "\"/>"));
        }
        assertTrue(readed.contains("<name>Apache " + mavenProject.getName() + "</name>"));
        assertTrue(readed.contains("<programming-language>Java</programming-language>"));
        assertTrue(readed.contains("<category rdf:resource=\"https://projects.apache.org/category/library\"/>"));
        assertTrue(
                readed.contains("<mailing-list rdf:resource=\"" + mavenProject.getUrl() + "/mailing-lists.html\"/>"));

        // ASF ext
        assertTrue(readed.contains("<asfext:pmc rdf:resource=\"" + mavenProject.getUrl() + "\"/>"));
        assertTrue(readed.contains("<asfext:name>Apache " + mavenProject.getName() + "</asfext:name>"));
        assertTrue(readed.contains("<asfext:charter>"));
        assertTrue(readed.contains("<asfext:chair>"));
    }

    /**
     * Verify the generation of a DOAP file with extra extension.
     *
     * @throws Exception if any
     */
    @Test
    @InjectMojo(goal = "generate", pom = "doap-extra-configuration-plugin-config.xml")
    @Basedir("/unit/doap-configuration/")
    void testGeneratedExtraDoap(DoapMojo mojo) throws Exception {

        mojo.execute();

        Path doapFile = Paths.get(getBasedir(), "target/doap-extra-configuration.rdf");
        assertTrue(Files.exists(doapFile), "Doap File was not generated!");

        String readed = readFile(doapFile);

        assertTrue(readed.contains("<ciManagement rdf:resource=\"http://ci.foo.org\"/>"));
        assertTrue(readed.contains("<asfext:status>active</asfext:status>"));
        assertTrue(readed.contains("<labs:status>active</labs:status>"));
    }

    /**
     * Verify that, by default, <code>doap:file-release</code> points at the artifact of the project's packaging.
     *
     * @throws Exception if any
     */
    @Test
    @InjectMojo(goal = "generate", pom = "doap-configuration-plugin-config.xml")
    @Basedir("/unit/doap-configuration/")
    void testFileReleaseDefaultsToPackaging(DoapMojo mojo) throws Exception {
        String readed = generateWithReleaseRepository(mojo);

        assertTrue(readed.contains("<revision>1.0</revision>"));
        assertTrue(readed.contains("<file-release>file:"));
        assertTrue(readed.contains("/resources/test/resources-test/1.0/resources-test-1.0.jar</file-release>"));
        assertTrue(readed.contains("<created>2008-01-01</created>"));
        assertFalse(readed.contains("resources-test-1.0-source-release.zip"));
    }

    /**
     * Verify that <code>fileReleaseClassifier</code> and <code>fileReleaseType</code> redirect
     * <code>doap:file-release</code> to another artifact of the release, here the ASF source-release archive.
     *
     * @throws Exception if any
     */
    @Test
    @InjectMojo(goal = "generate", pom = "doap-configuration-plugin-config.xml")
    @MojoParameter(name = "fileReleaseClassifier", value = "source-release")
    @MojoParameter(name = "fileReleaseType", value = "zip")
    @Basedir("/unit/doap-configuration/")
    void testFileReleaseClassifierAndType(DoapMojo mojo) throws Exception {
        String readed = generateWithReleaseRepository(mojo);

        assertTrue(readed.contains("<revision>1.0</revision>"));
        assertTrue(readed.contains("<file-release>file:"));
        assertTrue(readed.contains(
                "/resources/test/resources-test/1.0/resources-test-1.0-source-release.zip</file-release>"));
        assertFalse(readed.contains("resources-test-1.0.jar"));
    }

    /**
     * Run the mojo against a file-based release repository holding version 1.0 of the test project, as both a jar
     * and a source-release zip, and return the generated DOAP file.
     */
    private String generateWithReleaseRepository(DoapMojo mojo) throws Exception {
        MavenXpp3Reader pomReader = new MavenXpp3Reader();
        try (InputStream in = Files.newInputStream(
                getTestFile("doap-configuration-plugin-config.xml").toPath())) {
            mavenProject.setModel(pomReader.read(in));
        }

        Path repository = Paths.get(getBasedir(), "target", "release-repo");
        Path artifactDir = repository.resolve("resources/test/resources-test");
        Files.createDirectories(artifactDir.resolve("1.0"));
        Files.write(
                artifactDir.resolve("maven-metadata.xml"),
                ("<metadata>\n"
                                + "  <groupId>resources.test</groupId>\n"
                                + "  <artifactId>resources-test</artifactId>\n"
                                + "  <versioning>\n"
                                + "    <latest>1.0</latest>\n"
                                + "    <release>1.0</release>\n"
                                + "    <versions>\n"
                                + "      <version>1.0</version>\n"
                                + "    </versions>\n"
                                + "    <lastUpdated>20080101120000</lastUpdated>\n"
                                + "  </versioning>\n"
                                + "</metadata>\n")
                        .getBytes(StandardCharsets.UTF_8));
        Files.write(artifactDir.resolve("1.0/resources-test-1.0.jar"), new byte[0]);
        Files.write(artifactDir.resolve("1.0/resources-test-1.0-source-release.zip"), new byte[0]);

        // writeReleases() only reads versioning metadata from repositories that serve releases but not snapshots
        RemoteRepository remoteRepository = new RemoteRepository.Builder(
                        "releases",
                        "default",
                        StringUtils.chomp(repository.toUri().toString(), "/"))
                .setSnapshotPolicy(new RepositoryPolicy(
                        false, RepositoryPolicy.UPDATE_POLICY_NEVER, RepositoryPolicy.CHECKSUM_POLICY_WARN))
                .build();
        setVariableValueToObject(mojo, "remoteRepositories", Collections.singletonList(remoteRepository));

        mojo.execute();

        Path doapFile = Paths.get(getBasedir(), "target/doap-configuration.rdf");
        assertTrue(Files.exists(doapFile), "Doap File was not generated!");
        return readFile(doapFile);
    }

    /**
     * Verify that a POM with empty scm, issueManagement, organization and prerequisites elements still
     * generates a DOAP file.
     *
     * @throws Exception if any
     */
    @Test
    @InjectMojo(goal = "generate", pom = "minimal-plugin-config.xml")
    @Basedir("/unit/minimal/")
    void testGeneratedDoapForMinimalPom(DoapMojo mojo) throws Exception {
        MavenXpp3Reader pomReader = new MavenXpp3Reader();
        try (InputStream in =
                Files.newInputStream(getTestFile("minimal-plugin-config.xml").toPath())) {
            mavenProject.setModel(pomReader.read(in));
        }

        mojo.execute();

        Path doapFile = Paths.get(getBasedir(), "target/doap_minimal.rdf");
        assertTrue(Files.exists(doapFile), "Doap File was not generated!");
        assertTrue(readFile(doapFile).contains("<name>minimal</name>"));
    }

    /**
     * Verify that an ASF project fails when the first sentence of the short description is longer than
     * ten words.
     *
     * @throws Exception if any
     */
    @Test
    @InjectMojo(goal = "generate", pom = "asf-doap-configuration-plugin-config.xml")
    @Basedir("/unit/asf-doap-configuration/")
    void testShortDescTooLongFailsForASF(DoapMojo mojo) throws Exception {
        MavenXpp3Reader pomReader = new MavenXpp3Reader();
        try (InputStream in = Files.newInputStream(
                getTestFile("asf-doap-configuration-plugin-config.xml").toPath())) {
            mavenProject.setModel(pomReader.read(in));
        }
        DoapOptions doapOptions = getVariableValueFromObject(mojo, "doapOptions");
        // the length check applies when the short description falls back to the description
        String description = "Tests the check of a simple plugin Tests the check of a simple plugin.";
        doapOptions.setDescription(description);
        doapOptions.setShortdesc(description);
        setVariableValueToObject(mojo, "doapOptions", doapOptions);

        MojoExecutionException e = assertThrows(MojoExecutionException.class, mojo::execute);

        assertEquals("The generated DOAP doesn't respect ASF rules, see above.", e.getMessage());
        verify(log)
                .error("The <doapOptions><shortdesc/></doapOptions> first sentence is too long maximum words "
                        + "number is 10.");
    }

    /**
     * Verify that a Git connection is written as a DOAP Git repository with a plain URL as its location.
     *
     * @throws Exception if any
     */
    @Test
    @InjectMojo(goal = "generate", pom = "doap-configuration-plugin-config.xml")
    @Basedir("/unit/doap-configuration/")
    void testGitRepository(DoapMojo mojo) throws Exception {
        MavenXpp3Reader pomReader = new MavenXpp3Reader();
        try (InputStream in = Files.newInputStream(
                getTestFile("doap-configuration-plugin-config.xml").toPath())) {
            mavenProject.setModel(pomReader.read(in));
        }
        mavenProject.getScm().setConnection("scm:git:https://git.example.org/doap-plugin.git");
        mavenProject.getScm().setDeveloperConnection("scm:git|https://user@git.example.org/doap.git");
        setVariableValueToObject(mojo, "about", mavenProject.getUrl());

        mojo.execute();

        String readed = readFile(Paths.get(getBasedir(), "target/doap-configuration.rdf"));
        assertFalse(readed.contains("<SVNRepository>"));
        assertTrue(readed.contains("<GitRepository>"));
        assertTrue(readed.contains("<location rdf:resource=\"https://git.example.org/doap-plugin.git\"/>"));
        assertTrue(readed.contains("<location rdf:resource=\"https://git.example.org/doap.git\"/>"));
    }

    private String readFile(Path file) throws IOException {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }
}
