package com.bcsystems.siga.mail;

import jakarta.mail.*;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import jakarta.mail.internet.MimeUtility;
import jakarta.mail.util.ByteArrayDataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

/** Encapsula toda comunicación IMAPS/SMTPS. No registra ni expone contraseñas. */
@Component
public class IonosMailClient {
    private final String imapHost;
    private final int imapPort;
    private final String smtpHost;
    private final int smtpPort;
    private final long maxAttachmentSize;
    private final int defaultPageSize;

    public IonosMailClient(
            @Value("${app.mail.imap.host}") String imapHost,
            @Value("${app.mail.imap.port}") int imapPort,
            @Value("${app.mail.smtp.host}") String smtpHost,
            @Value("${app.mail.smtp.port}") int smtpPort,
            @Value("${app.mail.max-attachment-size}") long maxAttachmentSize,
            @Value("${app.mail.page-size:25}") int defaultPageSize) {
        this.imapHost = imapHost;
        this.imapPort = imapPort;
        this.smtpHost = smtpHost;
        this.smtpPort = smtpPort;
        this.maxAttachmentSize = maxAttachmentSize;
        this.defaultPageSize = Math.max(5, Math.min(defaultPageSize, 100));
    }

    public void validarCredenciales(String correo, String password) {
        Store store = null;
        try {
            store = abrirStore(correo, password);
        } catch (MessagingException ex) {
            throw new MailConnectionException("No se pudieron validar las credenciales IONOS", ex);
        } finally {
            cerrar(store);
        }
    }

    public List<MailFolder> carpetas(String correo, String password) {
        Store store = abrirStoreSeguro(correo, password);
        try {
            Folder root = store.getDefaultFolder();
            Folder[] folders = root.list("*");
            List<MailFolder> result = new ArrayList<>();
            for (Folder folder : folders) {
                if ((folder.getType() & Folder.HOLDS_MESSAGES) == 0) continue;
                int total = 0;
                int unread = 0;
                total = Math.max(0, folder.getMessageCount());
                unread = Math.max(0, folder.getUnreadMessageCount());
                String fullName = folder.getFullName();
                result.add(new MailFolder(fullName, etiquetaCarpeta(fullName), total, Math.max(0, unread), esCarpetaSistema(fullName)));
            }
            if (result.stream().noneMatch(folder -> esCarpetaArchivo(folder.nombre()))) {
                try {
                    Folder archive = store.getFolder("Archive");
                    if (!archive.exists()) archive.create(Folder.HOLDS_MESSAGES);
                    if (archive.exists()) {
                        result.add(new MailFolder(archive.getFullName(), etiquetaCarpeta(archive.getFullName()), Math.max(0, archive.getMessageCount()), Math.max(0, archive.getUnreadMessageCount()), true));
                    }
                } catch (MessagingException ignored) {
                    // Algunas cuentas no permiten crear carpetas IMAP; se conservan las carpetas disponibles.
                }
            }
            result.sort(Comparator.comparingInt((MailFolder f) -> prioridadCarpeta(f.nombre)).thenComparing(MailFolder::nombre, String.CASE_INSENSITIVE_ORDER));
            return result;
        } catch (MessagingException ex) {
            throw new MailConnectionException("No se pudieron cargar las carpetas del correo", ex);
        } finally {
            cerrar(store);
        }
    }

    public MailSummaryCount resumen(String correo, String password) {
        Store store = abrirStoreSeguro(correo, password);
        Folder inbox = null;
        try {
            inbox = abrirCarpeta(store, "INBOX", Folder.READ_ONLY);
            return new MailSummaryCount(Math.max(0, inbox.getUnreadMessageCount()), Math.max(0, inbox.getMessageCount()));
        } catch (MessagingException ex) {
            throw new MailConnectionException("No se pudo consultar el resumen del correo", ex);
        } finally {
            cerrar(inbox);
            cerrar(store);
        }
    }

    public MailPage mensajes(String correo, String password, String carpeta, int pagina, int tamano, String busqueda) {
        Store store = abrirStoreSeguro(correo, password);
        Folder folder = null;
        try {
            int size = Math.max(5, Math.min(tamano <= 0 ? defaultPageSize : tamano, 100));
            folder = abrirCarpeta(store, carpeta, Folder.READ_ONLY);
            int total = folder.getMessageCount();
            if (total == 0) return new MailPage(List.of(), pagina, size, false);
            List<MailSummary> matches = new ArrayList<>();
            if (busqueda == null || busqueda.isBlank()) {
                int end = total - (Math.max(0, pagina) * size);
                if (end <= 0) return new MailPage(List.of(), pagina, size, false);
                int start = Math.max(1, end - size + 1);
                Message[] messages = folder.getMessages(start, end);
                for (int i = messages.length - 1; i >= 0; i--) matches.add(resumen(folder, messages[i]));
                return new MailPage(matches, pagina, size, start > 1);
            }
            // La búsqueda se hace sobre todo el folder para no ocultar coincidencias de páginas posteriores.
            Message[] messages = folder.getMessages(1, total);
            for (int i = messages.length - 1; i >= 0; i--) {
                MailSummary row = resumen(folder, messages[i]);
                if (coincide(row, busqueda)) matches.add(row);
            }
            int offset = Math.max(0, pagina) * size;
            if (offset >= matches.size()) return new MailPage(List.of(), pagina, size, false);
            int to = Math.min(offset + size, matches.size());
            return new MailPage(matches.subList(offset, to), pagina, size, to < matches.size());
        } catch (MessagingException | IOException ex) {
            throw new MailConnectionException("No se pudieron cargar los mensajes", ex);
        } finally {
            cerrar(folder);
            cerrar(store);
        }
    }

    public MailMessage mensaje(String correo, String password, String carpeta, long uid, boolean marcarLeido) {
        Store store = abrirStoreSeguro(correo, password);
        Folder folder = null;
        try {
            folder = abrirCarpeta(store, carpeta, marcarLeido ? Folder.READ_WRITE : Folder.READ_ONLY);
            Message message = obtenerPorUid(folder, uid);
            if (message == null) throw new MailNotFoundException("Mensaje no encontrado");
            if (marcarLeido && !message.isSet(Flags.Flag.SEEN)) message.setFlag(Flags.Flag.SEEN, true);
            return detalle(folder, message);
        } catch (MessagingException | IOException ex) {
            throw new MailConnectionException("No se pudo abrir el mensaje", ex);
        } finally {
            cerrar(folder);
            cerrar(store);
        }
    }

    public void marcarLeido(String correo, String password, String carpeta, long uid, boolean leido) {
        Store store = abrirStoreSeguro(correo, password);
        Folder folder = null;
        try {
            folder = abrirCarpeta(store, carpeta, Folder.READ_WRITE);
            Message message = obtenerPorUid(folder, uid);
            if (message == null) throw new MailNotFoundException("Mensaje no encontrado");
            message.setFlag(Flags.Flag.SEEN, leido);
        } catch (MessagingException ex) {
            throw new MailConnectionException("No se pudo actualizar el estado del mensaje", ex);
        } finally {
            cerrar(folder);
            cerrar(store);
        }
    }

    public void mover(String correo, String password, String carpeta, long uid, String destino) {
        Store store = abrirStoreSeguro(correo, password);
        Folder source = null;
        Folder target = null;
        try {
            source = abrirCarpeta(store, carpeta, Folder.READ_WRITE);
            Message message = obtenerPorUid(source, uid);
            if (message == null) throw new MailNotFoundException("Mensaje no encontrado");
            target = abrirCarpeta(store, destino, Folder.READ_WRITE);
            source.copyMessages(new Message[]{message}, target);
            message.setFlag(Flags.Flag.DELETED, true);
            source.expunge();
        } catch (MessagingException ex) {
            throw new MailConnectionException("No se pudo mover el mensaje", ex);
        } finally {
            cerrar(source);
            cerrar(target);
            cerrar(store);
        }
    }

    public void eliminar(String correo, String password, String carpeta, long uid) {
        Store store = abrirStoreSeguro(correo, password);
        Folder folder = null;
        try {
            folder = abrirCarpeta(store, carpeta, Folder.READ_WRITE);
            Message message = obtenerPorUid(folder, uid);
            if (message == null) throw new MailNotFoundException("Mensaje no encontrado");
            message.setFlag(Flags.Flag.DELETED, true);
            folder.expunge();
        } catch (MessagingException ex) {
            throw new MailConnectionException("No se pudo eliminar el mensaje", ex);
        } finally {
            cerrar(folder);
            cerrar(store);
        }
    }

    public MailAttachment adjunto(String correo, String password, String carpeta, long uid, String adjuntoId) {
        Store store = abrirStoreSeguro(correo, password);
        Folder folder = null;
        try {
            folder = abrirCarpeta(store, carpeta, Folder.READ_ONLY);
            Message message = obtenerPorUid(folder, uid);
            if (message == null) throw new MailNotFoundException("Mensaje no encontrado");
            Part part = encontrarParte(message, adjuntoId);
            if (part == null || !esAdjunto(part)) throw new MailNotFoundException("Adjunto no encontrado");
            return new MailAttachment(adjuntoId, nombreParte(part), tipoParte(part), part.getInputStream().readAllBytes());
        } catch (MessagingException | IOException ex) {
            throw new MailConnectionException("No se pudo descargar el adjunto", ex);
        } finally {
            cerrar(folder);
            cerrar(store);
        }
    }

    public void enviar(String correo, String password, CorreoEnvio envio) {
        validarArchivos(envio.archivos());
        try {
            Properties props = propiedadesSmtp(correo, password);
            Session session = Session.getInstance(props, new Authenticator() {
                @Override protected PasswordAuthentication getPasswordAuthentication() {
                    return new PasswordAuthentication(correo, password);
                }
            });
            MimeMessage message = construirMensaje(session, correo, envio, true);
            Transport.send(message);
            guardarEnviados(correo, password, message);
        } catch (MessagingException | IOException ex) {
            throw new MailConnectionException("IONOS no pudo enviar el correo", ex);
        }
    }

    private void guardarEnviados(String correo, String password, MimeMessage message) {
        Store store = null;
        Folder sent = null;
        try {
            store = abrirStore(correo, password);
            sent = abrirCarpetaEnviados(store);
            message.setFlag(Flags.Flag.SEEN, true);
            sent.appendMessages(new Message[]{message});
        } catch (MessagingException ex) {
            // El envío SMTP ya fue exitoso; no se revierte por una falla de archivado.
        } finally {
            cerrar(sent);
            cerrar(store);
        }
    }

    private Folder abrirCarpetaEnviados(Store store) throws MessagingException {
        try {
            return abrirCarpetaPorTipo(store, 0, "Sent", "Sent Items", "Sent Messages", "Enviados", "INBOX.Sent", "INBOX/Enviados");
        } catch (MailNotFoundException ex) {
            // Algunos buzones IONOS no publican la carpeta especial en LIST; se crea el alias estándar.
            Folder fallback = store.getFolder("Sent");
            if (!fallback.exists()) fallback.create(Folder.HOLDS_MESSAGES);
            fallback.open(Folder.READ_WRITE);
            return fallback;
        }
    }

    public void guardarBorrador(String correo, String password, CorreoEnvio envio) {
        validarArchivos(envio.archivos());
        Store store = abrirStoreSeguro(correo, password);
        Folder drafts = null;
        try {
            Session session = Session.getInstance(new Properties());
            MimeMessage message = construirMensaje(session, correo, envio, false);
            drafts = abrirCarpetaPorTipo(store, 0, "Drafts", "Borradores", "INBOX.Drafts", "INBOX/Borradores");
            drafts.appendMessages(new Message[]{message});
        } catch (MessagingException | IOException ex) {
            throw new MailConnectionException("No se pudo guardar el borrador", ex);
        } finally {
            cerrar(drafts);
            cerrar(store);
        }
    }

    private Store abrirStoreSeguro(String correo, String password) {
        try {
            return abrirStore(correo, password);
        } catch (MessagingException ex) {
            throw new MailConnectionException("No se pudo conectar con IONOS", ex);
        }
    }

    private Store abrirStore(String correo, String password) throws MessagingException {
        Properties props = new Properties();
        props.put("mail.imaps.host", imapHost);
        props.put("mail.imaps.port", String.valueOf(imapPort));
        props.put("mail.imaps.ssl.enable", "true");
        props.put("mail.imaps.connectiontimeout", "10000");
        props.put("mail.imaps.timeout", "20000");
        props.put("mail.imaps.writetimeout", "20000");
        Session session = Session.getInstance(props);
        Store store = session.getStore("imaps");
        store.connect(imapHost, imapPort, correo, password);
        return store;
    }

    private Folder abrirCarpeta(Store store, String nombre, int mode) throws MessagingException {
        if (nombre == null || nombre.isBlank()) nombre = "INBOX";
        Folder folder = store.getFolder(nombre.trim());
        if (!folder.exists() || (folder.getType() & Folder.HOLDS_MESSAGES) == 0) throw new MailNotFoundException("Carpeta no encontrada");
        folder.open(mode);
        return folder;
    }

    private Folder abrirCarpetaPorTipo(Store store, int tipo, String... nombres) throws MessagingException {
        for (Folder folder : store.getDefaultFolder().list("*")) {
            if ((tipo != 0 && (folder.getType() & tipo) != 0) || Arrays.stream(nombres).anyMatch(n -> {
                String full = folder.getFullName();
                return n.equalsIgnoreCase(full) || full.endsWith("/" + n) || full.endsWith("." + n);
            })) {
                if (!folder.isOpen()) folder.open(Folder.READ_WRITE);
                return folder;
            }
        }
        throw new MailNotFoundException("Carpeta de borradores no encontrada");
    }

    private Message obtenerPorUid(Folder folder, long uid) throws MessagingException {
        if (folder instanceof UIDFolder uidFolder) return uidFolder.getMessageByUID(uid);
        throw new MessagingException("El servidor no soporta identificadores UID");
    }

    private MailSummary resumen(Folder folder, Message message) throws MessagingException, IOException {
        long uid = ((UIDFolder) folder).getUID(message);
        Address from = first(message.getFrom());
        String body = extraerTexto(message);
        return new MailSummary(uid, folder.getFullName(), direccion(from), nombre(from), direcciones(message.getRecipients(Message.RecipientType.TO)), asunto(message), fecha(message), message.isSet(Flags.Flag.SEEN), contieneAdjuntos(message), vistaPrevia(body));
    }

    private String extraerTexto(Part part) throws MessagingException, IOException {
        if (esAdjunto(part)) return "";
        if (part.isMimeType("text/plain")) {
            Object content = part.getContent();
            return content == null ? "" : String.valueOf(content);
        }
        if (part.isMimeType("text/html")) {
            Object content = part.getContent();
            return content == null ? "" : String.valueOf(content).replaceAll("<[^>]*>", " ").replace("&nbsp;", " ");
        }
        if (part.isMimeType("multipart/*")) {
            Multipart multipart = (Multipart) part.getContent();
            StringBuilder text = new StringBuilder();
            for (int i = 0; i < multipart.getCount(); i++) {
                String child = extraerTexto(multipart.getBodyPart(i));
                if (!child.isBlank()) text.append(child).append('\n');
            }
            return text.toString();
        }
        return "";
    }

    private boolean contieneAdjuntos(Part part) throws MessagingException, IOException {
        if (esAdjunto(part)) return true;
        if (!part.isMimeType("multipart/*")) return false;
        Multipart multipart = (Multipart) part.getContent();
        for (int i = 0; i < multipart.getCount(); i++) if (contieneAdjuntos(multipart.getBodyPart(i))) return true;
        return false;
    }

    private MailMessage detalle(Folder folder, Message message) throws MessagingException, IOException {
        long uid = ((UIDFolder) folder).getUID(message);
        Address from = first(message.getFrom());
        BodyData body = extraerCuerpo(message);
        List<MailAttachment> attachments = body.adjuntos();
        List<CorreoAdjuntoData> data = attachments.stream().map(a -> new CorreoAdjuntoData(a.id(), a.nombre(), a.tipo(), a.datos().length)).toList();
        return new MailMessage(uid, folder.getFullName(), direccion(from), nombre(from), direcciones(message.getRecipients(Message.RecipientType.TO)), direcciones(message.getRecipients(Message.RecipientType.CC)), asunto(message), fecha(message), message.isSet(Flags.Flag.SEEN), body.texto(), data);
    }

    private BodyData extraerCuerpo(Part part) throws MessagingException, IOException {
        StringBuilder text = new StringBuilder();
        List<MailAttachment> attachments = new ArrayList<>();
        extraerParte(part, "", text, attachments);
        return new BodyData(text.toString().trim(), attachments);
    }

    private void extraerParte(Part part, String path, StringBuilder text, List<MailAttachment> attachments) throws MessagingException, IOException {
        if (esAdjunto(part)) {
            attachments.add(new MailAttachment(path.isBlank() ? "1" : path, nombreParte(part), tipoParte(part), part.getInputStream().readAllBytes()));
            return;
        }
        if (part.isMimeType("text/plain")) {
            Object content = part.getContent();
            if (content != null) text.append(content).append('\n');
            return;
        }
        if (part.isMimeType("text/html")) {
            Object content = part.getContent();
            if (text.isEmpty() && content != null) text.append(((String) content).replaceAll("<[^>]*>", " ").replace("&nbsp;", " ")).append('\n');
            return;
        }
        if (part.isMimeType("multipart/*")) {
            Multipart multipart = (Multipart) part.getContent();
            for (int i = 0; i < multipart.getCount(); i++) extraerParte(multipart.getBodyPart(i), path.isBlank() ? String.valueOf(i + 1) : path + "." + (i + 1), text, attachments);
        }
    }

    private Part encontrarParte(Part part, String buscado) throws MessagingException, IOException {
        if (buscado == null || buscado.isBlank()) return null;
        return encontrarParte(part, buscado, "");
    }

    private Part encontrarParte(Part part, String buscado, String prefijo) throws MessagingException, IOException {
        if (part.isMimeType("multipart/*")) {
            Multipart multipart = (Multipart) part.getContent();
            for (int i = 0; i < multipart.getCount(); i++) {
                String id = prefijo.isBlank() ? String.valueOf(i + 1) : prefijo + "." + (i + 1);
                Part child = multipart.getBodyPart(i);
                if (id.equals(buscado) && esAdjunto(child)) return child;
                if (buscado.startsWith(id + ".")) {
                    Part found = encontrarParte(child, buscado, id);
                    if (found != null) return found;
                }
            }
        }
        return prefijo.equals(buscado) && esAdjunto(part) ? part : null;
    }

    private MimeMessage construirMensaje(Session session, String correo, CorreoEnvio envio, boolean requireRecipient) throws MessagingException, IOException {
        if (requireRecipient && (envio.para() == null || envio.para().isBlank())) throw new MailValidationException("Debes indicar al menos un destinatario");
        MimeMessage message = new MimeMessage(session);
        message.setFrom(new InternetAddress(correo));
        agregarDirecciones(message, Message.RecipientType.TO, envio.para());
        agregarDirecciones(message, Message.RecipientType.CC, envio.cc());
        agregarDirecciones(message, Message.RecipientType.BCC, envio.cco());
        message.setSubject(envio.asunto() == null ? "" : envio.asunto(), StandardCharsets.UTF_8.name());
        MimeMultipart multipart = new MimeMultipart();
        MimeBodyPart body = new MimeBodyPart();
        body.setText(envio.cuerpo() == null ? "" : envio.cuerpo(), StandardCharsets.UTF_8.name());
        multipart.addBodyPart(body);
        for (MultipartFile file : envio.archivos()) {
            MimeBodyPart attachment = new MimeBodyPart();
            attachment.setDataHandler(new jakarta.activation.DataHandler(new ByteArrayDataSource(file.getBytes(), tipoArchivo(file))));
            attachment.setFileName(nombreArchivo(file));
            multipart.addBodyPart(attachment);
        }
        message.setContent(multipart);
        message.saveChanges();
        return message;
    }

    private void agregarDirecciones(MimeMessage message, Message.RecipientType type, String values) throws AddressException, MessagingException {
        if (values != null && !values.isBlank()) message.addRecipients(type, InternetAddress.parse(values, false));
    }

    private Properties propiedadesSmtp(String correo, String password) {
        Properties props = new Properties();
        props.put("mail.smtp.host", smtpHost);
        props.put("mail.smtp.port", String.valueOf(smtpPort));
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.ssl.enable", smtpPort == 465 ? "true" : "false");
        props.put("mail.smtp.starttls.enable", smtpPort == 587 ? "true" : "false");
        props.put("mail.smtp.connectiontimeout", "10000");
        props.put("mail.smtp.timeout", "20000");
        props.put("mail.smtp.writetimeout", "20000");
        props.put("mail.smtp.ssl.checkserveridentity", "true");
        return props;
    }

    private void validarArchivos(List<MultipartFile> files) {
        for (MultipartFile file : files) {
            if (file == null || file.isEmpty()) continue;
            if (file.getSize() > maxAttachmentSize) throw new MailValidationException("El archivo " + nombreArchivo(file) + " supera el tamaño permitido");
        }
    }

    private String tipoArchivo(MultipartFile file) { return file.getContentType() == null || file.getContentType().isBlank() ? "application/octet-stream" : file.getContentType(); }
    private String nombreArchivo(MultipartFile file) { return file.getOriginalFilename() == null || file.getOriginalFilename().isBlank() ? "archivo" : file.getOriginalFilename().replaceAll("[\\r\\n\\\\/]", "_"); }
    private String nombreParte(Part part) throws MessagingException, IOException { return part.getFileName() == null || part.getFileName().isBlank() ? "adjunto" : MimeUtility.decodeText(part.getFileName()); }
    private String tipoParte(Part part) throws MessagingException { return part.getContentType() == null ? "application/octet-stream" : part.getContentType().split(";", 2)[0]; }
    private boolean esAdjunto(Part part) throws MessagingException { return Part.ATTACHMENT.equalsIgnoreCase(part.getDisposition()) || (part.getFileName() != null && !part.getFileName().isBlank()); }
    private Address first(Address[] addresses) { return addresses == null || addresses.length == 0 ? null : addresses[0]; }
    private String direccion(Address address) { return address instanceof InternetAddress ia ? ia.getAddress() : address == null ? "" : address.toString(); }
    private String nombre(Address address) { return address instanceof InternetAddress ia && ia.getPersonal() != null ? ia.getPersonal() : direccion(address); }
    private String direcciones(Address[] addresses) { return addresses == null ? "" : Arrays.stream(addresses).map(this::direccion).filter(s -> !s.isBlank()).reduce((a, b) -> a + ", " + b).orElse(""); }
    private String asunto(Message message) throws MessagingException { return message.getSubject() == null ? "(Sin asunto)" : message.getSubject(); }
    private LocalDateTime fecha(Message message) throws MessagingException { Date date = message.getReceivedDate() != null ? message.getReceivedDate() : message.getSentDate(); return date == null ? null : LocalDateTime.ofInstant(date.toInstant(), ZoneId.systemDefault()); }
    private String vistaPrevia(String body) { String value = body == null ? "" : body.replaceAll("\\s+", " ").trim(); return value.length() > 140 ? value.substring(0, 140) + "…" : value; }
    private boolean coincide(MailSummary row, String search) { if (search == null || search.isBlank()) return true; String q = search.toLowerCase(Locale.ROOT); return (row.asunto() + " " + row.remitente() + " " + row.remitenteNombre() + " " + row.vistaPrevia()).toLowerCase(Locale.ROOT).contains(q); }
    private int prioridadCarpeta(String name) { String n = name.toLowerCase(Locale.ROOT); if (n.equals("inbox") || n.endsWith("/inbox")) return 0; if (n.contains("sent") || n.contains("enviado")) return 1; if (n.contains("draft") || n.contains("borrador")) return 2; if (esCarpetaArchivo(name)) return 3; if (n.contains("trash") || n.contains("papel")) return 4; if (n.contains("spam")) return 5; return 6; }
    private boolean esCarpetaArchivo(String name) { String n = name.toLowerCase(Locale.ROOT); return n.contains("archive") || n.contains("archiv"); }
    private boolean esCarpetaSistema(String name) { String n = name.toLowerCase(Locale.ROOT); return n.equals("inbox") || n.contains("sent") || n.contains("draft") || esCarpetaArchivo(name) || n.contains("trash") || n.contains("spam") || n.contains("papel"); }
    private String etiquetaCarpeta(String name) { String n = name.toLowerCase(Locale.ROOT); if (n.equals("inbox")) return "Bandeja de entrada"; if (n.contains("sent") || n.contains("enviado")) return "Enviados"; if (n.contains("draft") || n.contains("borrador")) return "Borradores"; if (esCarpetaArchivo(name)) return "Archivados"; if (n.contains("trash") || n.contains("papel")) return "Papelera"; if (n.contains("spam")) return "Spam"; int slash = name.lastIndexOf('/'); return slash >= 0 ? name.substring(slash + 1) : name; }
    private void cerrar(Store store) { try { if (store != null && store.isConnected()) store.close(); } catch (MessagingException ignored) {} }
    private void cerrar(Folder folder) { try { if (folder != null && folder.isOpen()) folder.close(false); } catch (MessagingException ignored) {} }

    public record MailFolder(String nombre, String etiqueta, int mensajes, int noLeidos, boolean sistema) {}
    public record MailSummaryCount(int pendientes, int total) {}
    public record MailPage(List<MailSummary> contenido, int pagina, int tamano, boolean hayMas) {}
    public record MailSummary(long uid, String carpeta, String remitente, String remitenteNombre, String para, String asunto, LocalDateTime fecha, boolean leido, boolean tieneAdjuntos, String vistaPrevia) {}
    public record MailMessage(long uid, String carpeta, String remitente, String remitenteNombre, String para, String cc, String asunto, LocalDateTime fecha, boolean leido, String cuerpo, List<CorreoAdjuntoData> adjuntos) {}
    public record MailAttachment(String id, String nombre, String tipo, byte[] datos) {}
    public record CorreoAdjuntoData(String id, String nombre, String tipo, long tamano) {}
    public record CorreoEnvio(String para, String cc, String cco, String asunto, String cuerpo, List<MultipartFile> archivos) { public CorreoEnvio { archivos = archivos == null ? List.of() : archivos; } }
    private record BodyData(String texto, List<MailAttachment> adjuntos) {}
    public record AttachmentDownload(String nombre, String tipo, byte[] datos) {}

    public static class MailConnectionException extends RuntimeException { public MailConnectionException(String message, Throwable cause) { super(message, cause); } }
    public static class MailValidationException extends RuntimeException { public MailValidationException(String message) { super(message); } }
    public static class MailNotFoundException extends RuntimeException { public MailNotFoundException(String message) { super(message); } }
}
