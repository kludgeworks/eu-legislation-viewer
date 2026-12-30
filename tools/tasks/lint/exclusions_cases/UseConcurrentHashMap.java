// SPDX-License-Identifier: MIT
import java.util.HashMap;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
class Shared {
  private final Map<String, String> shared = new HashMap<>(); // fires

  void use() {
    Map<String, String> map = new HashMap<>();
  }
}

class Confined {
  private final Map<String, String> confined = new HashMap<>();
}
