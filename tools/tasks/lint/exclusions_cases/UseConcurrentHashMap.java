// SPDX-License-Identifier: MIT
import java.util.HashMap;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
class Shared {
  void use() {
    Map<String, String> map = new HashMap<>(); // fires
  }
}

class Confined {
  void use() {
    Map<String, String> map = new HashMap<>();
  }
}
