package dev.foundry.io;

import dev.foundry.exception.FileProcessingException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;
import org.springframework.stereotype.Component;
import tools.jackson.dataformat.xml.XmlFactory;
import tools.jackson.dataformat.xml.XmlMapper;
import tools.jackson.dataformat.xml.annotation.JacksonXmlElementWrapper;
import tools.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import tools.jackson.dataformat.xml.annotation.JacksonXmlRootElement;

@Component
public class XmlUserFileCodec {

    private static final String XML_DECLARATION = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n";

    private final XmlMapper xmlMapper;

    public XmlUserFileCodec() {
        XMLInputFactory xmlInputFactory = XMLInputFactory.newFactory();
        xmlInputFactory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        xmlInputFactory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        XmlFactory xmlFactory = XmlFactory.builder()
                .xmlInputFactory(xmlInputFactory)
                .build();
        this.xmlMapper = XmlMapper.builder(xmlFactory).build();
    }

    public List<ImportedUserRow> read(InputStream inputStream) {
        try {
            XmlImportUsers wrapper = xmlMapper.readValue(inputStream, XmlImportUsers.class);
            List<ImportedUserRow> rows = new ArrayList<>();
            if (wrapper == null || wrapper.users == null) {
                return rows;
            }
            int rowNo = 2;
            for (XmlImportUser item : wrapper.users) {
                rows.add(new ImportedUserRow(
                        rowNo++,
                        trimToNull(item.username),
                        trimToNull(item.firstName),
                        trimToNull(item.lastName),
                        trimToNull(item.email)
                ));
            }
            return rows;
        } catch (RuntimeException ex) {
            throw new FileProcessingException("errors.convert", ex);
        }
    }

    public void write(OutputStream outputStream, Consumer<Consumer<ExportedUserRow>> rowStreamer) {
        try {
            XMLOutputFactory outputFactory = XMLOutputFactory.newFactory();
            XMLStreamWriter xmlWriter = outputFactory.createXMLStreamWriter(outputStream, StandardCharsets.UTF_8.name());
            outputStream.write(XML_DECLARATION.getBytes(StandardCharsets.UTF_8));
            xmlWriter.writeStartElement("users");
            xmlWriter.writeCharacters("\n");

            rowStreamer.accept(row -> {
                try {
                    xmlWriter.writeCharacters("  ");
                    xmlWriter.writeStartElement("user");
                    writeElement(xmlWriter, "username", row.username());
                    writeElement(xmlWriter, "firstName", row.firstName());
                    if (row.lastName() != null) {
                        writeElement(xmlWriter, "lastName", row.lastName());
                    }
                    writeElement(xmlWriter, "email", row.email());
                    xmlWriter.writeEndElement();
                    xmlWriter.writeCharacters("\n");
                } catch (XMLStreamException ex) {
                    throw new FileProcessingException("errors.convert", ex);
                }
            });

            xmlWriter.writeEndElement();
            xmlWriter.writeCharacters("\n");
            xmlWriter.flush();
            outputStream.flush();
        } catch (IOException | XMLStreamException ex) {
            throw new FileProcessingException("errors.convert", ex);
        }
    }

    private void writeElement(XMLStreamWriter xmlWriter, String name, String value) throws XMLStreamException {
        xmlWriter.writeStartElement(name);
        if (value != null) {
            xmlWriter.writeCharacters(value);
        }
        xmlWriter.writeEndElement();
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    @JacksonXmlRootElement(localName = "users")
    private static final class XmlImportUsers {
        @JacksonXmlElementWrapper(useWrapping = false)
        @JacksonXmlProperty(localName = "user")
        public List<XmlImportUser> users;
    }

    private static final class XmlImportUser {
        public String username;
        public String firstName;
        public String lastName;
        public String email;
    }
}
