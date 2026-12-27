package dev.foundry.io;

import com.fasterxml.jackson.annotation.JsonProperty;
import dev.foundry.exception.FileProcessingException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import javax.xml.stream.XMLInputFactory;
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
                        trimToNull(item.password),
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

    public byte[] write(List<ExportedUserRow> rows) {
        try {
            List<XmlExportUser> exportUsers = rows.stream()
                    .map(row -> new XmlExportUser(row.username(), row.firstName(), row.lastName(), row.email()))
                    .toList();
            String xmlBody = xmlMapper.writerWithDefaultPrettyPrinter()
                    .writeValueAsString(new XmlExportUsers(exportUsers));
            return (XML_DECLARATION + xmlBody).getBytes(StandardCharsets.UTF_8);
        } catch (RuntimeException ex) {
            throw new FileProcessingException("errors.convert", ex);
        }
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
        public String password;
        public String firstName;
        public String lastName;
        public String email;
    }

    @JacksonXmlRootElement(localName = "users")
    private record XmlExportUsers(
            @JacksonXmlElementWrapper(useWrapping = false)
            @JacksonXmlProperty(localName = "user")
            List<XmlExportUser> users
    ) {
    }

    private record XmlExportUser(
            @JsonProperty("username") String username,
            @JsonProperty("firstName") String firstName,
            @JsonProperty("lastName") String lastName,
            @JsonProperty("email") String email
    ) {
    }
}
