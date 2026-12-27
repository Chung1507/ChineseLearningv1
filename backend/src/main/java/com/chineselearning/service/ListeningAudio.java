package com.chineselearning.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import com.chineselearning.repository.StimulusRepository;
import com.chineselearning.repository.StimulusRepository.Stimulus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

@Service
public class ListeningAudio {
    private static final String VOICE = "cmn";
    private static final int MAX_BYTES = 2_097_152;
    private final StimulusRepository stimuli;
    private final JdbcClient db;
    private final String executable;
    private final String engineVersion;
    private volatile Boolean mandarinEnabled;
    private final java.util.concurrent.Semaphore synthesisSlots = new java.util.concurrent.Semaphore(2);

    public ListeningAudio(StimulusRepository stimuli, JdbcClient db,
                          @Value("${app.tts.espeak-executable:}") String executable,
                          @Value("${app.tts.cache-version:1}") String engineVersion) {
        this.stimuli = stimuli;
        this.db = db;
        this.executable = executable;
        this.engineVersion = engineVersion;
    }

    public Optional<Stimulus> listening(UUID id) {
        return stimuli.find(id).filter(stimulus -> "LISTENING".equals(stimulus.kind()));
    }

    public boolean available(UUID id, boolean browserAllowed) {
        return listening(id).filter(stimulus -> canSynthesize(stimulus) && (recording(stimulus).exists() || browserAllowed
            || db.sql("SELECT EXISTS (SELECT 1 FROM stimulus_audio_cache WHERE cache_key = ?)")
                .param(key(stimulus)).query(Boolean.class).single()
            || engineEnabled())).isPresent();
    }

    public Optional<byte[]> render(Stimulus stimulus) {
        try (var input = recording(stimulus).getInputStream()) {
            return Optional.of(input.readAllBytes());
        } catch (java.io.FileNotFoundException ignored) {
            // Continue with the configured synthesis engine when there is no matching recording.
        } catch (IOException failure) {
            return Optional.empty();
        }
        var cached = cache(stimulus);
        if (cached.isPresent() || !engineEnabled() || !canSynthesize(stimulus) || !synthesisSlots.tryAcquire()) {
            return cached;
        }
        Path input = null;
        Path output = null;
        Process process = null;
        try {
            input = Files.createTempFile("cl-tts-", ".txt");
            output = Files.createTempFile("cl-tts-", ".wav");
            Files.writeString(input, stimulus.textContent(), StandardCharsets.UTF_8);
            process = new ProcessBuilder(executable, "-v", VOICE, "-b", "1", "-f", input.toString(), "-w", output.toString())
                .redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start();
            if (!process.waitFor(5, TimeUnit.SECONDS) || process.exitValue() != 0
                || Files.size(output) > MAX_BYTES || Files.size(output) < 44) return Optional.empty();
            byte[] bytes = Files.readAllBytes(output);
            if (!new String(bytes, 0, 4, StandardCharsets.US_ASCII).equals("RIFF")
                || !new String(bytes, 8, 4, StandardCharsets.US_ASCII).equals("WAVE")) return Optional.empty();
            db.sql("INSERT INTO stimulus_audio_cache(cache_key, audio) VALUES (?, ?) ON CONFLICT DO NOTHING")
                .param(key(stimulus)).param(bytes).update();
            return Optional.of(bytes);
        } catch (IOException failure) {
            return Optional.empty();
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        } finally {
            if (process != null && process.isAlive()) process.destroyForcibly();
            delete(input);
            delete(output);
            synthesisSlots.release();
        }
    }

    private static boolean canSynthesize(Stimulus stimulus) {
        return !stimulus.textContent().isBlank() && stimulus.textContent().length() <= 400;
    }

    private boolean engineEnabled() {
        if (executable.isBlank() || !Files.isRegularFile(Path.of(executable))) return false;
        var verified = mandarinEnabled;
        if (verified != null) return verified;
        synchronized (this) {
            if (mandarinEnabled == null) mandarinEnabled = probeMandarin();
            return mandarinEnabled;
        }
    }

    private boolean probeMandarin() {
        Process process = null;
        try {
            process = new ProcessBuilder(executable, "--voices=cmn")
                .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            if (!process.waitFor(3, TimeUnit.SECONDS) || process.exitValue() != 0) return false;
            return new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8)
                .lines().anyMatch(line -> line.matches(".*\\bcmn\\b.*"));
        } catch (IOException failure) {
            return false;
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            return false;
        } finally {
            if (process != null && process.isAlive()) process.destroyForcibly();
        }
    }

    private Optional<byte[]> cache(Stimulus stimulus) {
        return db.sql("SELECT audio FROM stimulus_audio_cache WHERE cache_key = ?")
            .param(key(stimulus)).query((rs, row) -> rs.getBytes(1)).optional();
    }

    private String key(Stimulus stimulus) {
        return digest("espeak-ng|" + engineVersion + "|" + VOICE + "|zh-CN|" + stimulus.textContent());
    }

    private ClassPathResource recording(Stimulus stimulus) {
        return new ClassPathResource("listening/" + digest(stimulus.textContent()) + ".wav");
    }

    private String digest(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static void delete(Path path) {
        if (path != null) try { Files.deleteIfExists(path); } catch (IOException ignored) {}
    }
}
