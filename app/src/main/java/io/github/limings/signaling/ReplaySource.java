package io.github.limings.signaling;

import java.io.IOException;
import java.io.InputStream;

interface ReplaySource {
    InputStream open() throws IOException;
}
