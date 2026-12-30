package dev.foundry.io;

import com.fasterxml.jackson.annotation.JsonRootName;
import dev.foundry.domain.User;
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
import org.springframework.util.StreamUtils;
import tools.jackson.dataformat.xml.XmlFactory;
import tools.jackson.dataformat.xml.XmlMapper;
import tools.jackson.dataformat.xml.annotation.JacksonXmlElementWrapper;
import tools.jackson.dataformat.xml.annotation.JacksonXmlProperty;

@Component
public class XmlUserFileCodec {

    private static final String XML_DECLARATION = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n";

    private final XmlMapper xmlMapper;
    private final XMLOutputFactory xmlOutputFactory = XMLOutputFactory.newFactory();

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
                        User.trimToNull(item.username),
                        User.trimToNull(item.firstName),
                        User.trimToNull(item.lastName),
                        User.trimToNull(item.email)
                ));
            }
            return rows;
        } catch (RuntimeException ex) {
            throw new FileProcessingException("errors.convert", ex);
        }
    }

    public void write(OutputStream outputStream, Consumer<Consumer<ExportedUserRow>> rowStreamer) {
        XMLStreamWriter xmlWriter = null;
        Throwable primaryFailure = null;
        try {
            OutputStream nonClosing = StreamUtils.nonClosing(outputStream);
            xmlWriter = xmlOutputFactory.createXMLStreamWriter(nonClosing, StandardCharsets.UTF_8.name());
            nonClosing.write(XML_DECLARATION.getBytes(StandardCharsets.UTF_8));
            xmlWriter.writeStartElement("users");
            xmlWriter.writeCharacters("\n");

            final XMLStreamWriter activeWriter = xmlWriter;
            rowStreamer.accept(row -> {
                try {
                    activeWriter.writeCharacters("  ");
                    activeWriter.writeStartElement("user");
                    writeElement(activeWriter, "username", row.username());
                    writeElement(activeWriter, "firstName", row.firstName());
                    if (row.lastName() != null) {
                        writeElement(activeWriter, "lastName", row.lastName());
                    }
                    writeElement(activeWriter, "email", row.email());
                    activeWriter.writeEndElement();
                    activeWriter.writeCharacters("\n");
                } catch (XMLStreamException ex) {
                    throw new FileProcessingException("errors.convert", ex);
                }
            });

            xmlWriter.writeEndElement();
            xmlWriter.writeCharacters("\n");
            xmlWriter.flush();
            nonClosing.flush();
        } catch (IOException | XMLStreamException ex) {
            primaryFailure = new FileProcessingException("errors.convert", ex);
            throw (FileProcessingException) primaryFailure;
        } catch (RuntimeException ex) {
            primaryFailure = ex;
            throw ex;
        } finally {
            if (xmlWriter != null) {
                try {
                    xmlWriter.close();
                } catch (XMLStreamException ex) {
                    FileProcessingException closeEx = new FileProcessingException("errors.convert", ex);
                    if (primaryFailure != null) {
                        primaryFailure.addSuppressed(closeEx);
                    } else {
                        throw closeEx;
                    }
                }
            }
        }
    }

    private void writeElement(XMLStreamWriter xmlWriter, String name, String value) throws XMLStreamException {
        xmlWriter.writeStartElement(name);
        if (value != null) {
            xmlWriter.writeCharacters(value);
        }
        xmlWriter.writeEndElement();
    }

    @JsonRootName("users")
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
