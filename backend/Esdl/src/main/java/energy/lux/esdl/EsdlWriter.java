package energy.lux.esdl;

import esdl.EnergySystem;
import esdl.EsdlPackage;
import esdl.util.EsdlResourceFactoryImpl;
import org.eclipse.emf.common.util.URI;
import org.eclipse.emf.ecore.resource.Resource;
import org.eclipse.emf.ecore.resource.ResourceSet;
import org.eclipse.emf.ecore.resource.impl.ResourceSetImpl;
import org.eclipse.emf.ecore.xmi.XMLResource;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

/**
 * Writes an energy system as an ESDL file, and reads one back, with TNO's ESDL library.
 */
final class EsdlWriter {
    private EsdlWriter() {
    }

    /**
     * The ESDL file of an energy system, in UTF-8.
     */
    static byte[] write(EnergySystem energySystem) throws IOException {
        Resource resource = resourceSet().createResource(URI.createURI("export.esdl"));
        resource.getContents().add(energySystem);
        ByteArrayOutputStream xml = new ByteArrayOutputStream();
        resource.save(xml, Map.of(XMLResource.OPTION_ENCODING, "UTF-8"));
        return valuesAsAttributes(xml.toByteArray());
    }

    /**
     * The file with the values of every time series profile in one attribute of the profile, separated by spaces, in
     * place of the element per value that EMF writes. It is the same ESDL and reads back the same, in a file about a
     * sixth of the size. EMF itself can write the values as an attribute too, but then puts it after the unit of the
     * profile, outside its start tag, so the values get lost.
     */
    private static byte[] valuesAsAttributes(byte[] xml) throws IOException {
        ByteArrayOutputStream file = new ByteArrayOutputStream(xml.length / 4);
        try (BufferedReader reader =
                new BufferedReader(new InputStreamReader(new ByteArrayInputStream(xml), StandardCharsets.UTF_8));
                BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(file, StandardCharsets.UTF_8))
        ) {
            String startTag = null;
            List<String> otherContent = new ArrayList<>();
            StringJoiner values = null;
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                String trimmed = line.strip();
                if (startTag == null) {
                    if (trimmed.startsWith("<profile ")
                            && trimmed.contains("xsi:type=\"esdl:TimeSeriesProfile\"")
                            && !trimmed.endsWith("/>")) {
                        startTag = line;
                        otherContent.clear();
                        values = new StringJoiner(" ");
                    } else {
                        writer.write(line);
                        writer.newLine();
                    }
                } else if (trimmed.startsWith("<values>") && trimmed.endsWith("</values>")) {
                    values.add(trimmed.substring("<values>".length(), trimmed.length() - "</values>".length()));
                } else if (trimmed.equals("</profile>")) {
                    writer.write(startTag, 0, startTag.length() - 1);
                    writer.write(" values=\"" + values + "\">");
                    writer.newLine();
                    for (String content : otherContent) {
                        writer.write(content);
                        writer.newLine();
                    }
                    writer.write(line);
                    writer.newLine();
                    startTag = null;
                } else {
                    otherContent.add(line);
                }
            }
            if (startTag != null) {
                throw new IllegalStateException("A profile in the file is not closed");
            }
        }
        return file.toByteArray();
    }

    /**
     * Reads an ESDL file back, as any user of TNO's library would.
     */
    static EnergySystem read(byte[] file) throws IOException {
        Resource resource = resourceSet().createResource(URI.createURI("read.esdl"));
        resource.load(new ByteArrayInputStream(file), Map.of());
        return (EnergySystem) resource.getContents().getFirst();
    }

    private static ResourceSet resourceSet() {
        ResourceSet resourceSet = new ResourceSetImpl();
        resourceSet.getResourceFactoryRegistry().getExtensionToFactoryMap().put("esdl", new EsdlResourceFactoryImpl());
        resourceSet.getPackageRegistry().put(EsdlPackage.eNS_URI, EsdlPackage.eINSTANCE);
        return resourceSet;
    }
}
