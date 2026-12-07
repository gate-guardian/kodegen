{
  description = "Development environment for kodegen";

  inputs = {
    nixpkgs.url = "github:NixOS/nixpkgs/nixpkgs-unstable";
  };

  outputs =
    { nixpkgs, ... }:
    let
      systems = [
        "x86_64-linux"
        "aarch64-linux"
        "x86_64-darwin"
        "aarch64-darwin"
      ];
      forEachSystem = nixpkgs.lib.genAttrs systems;
    in
    {
      devShells = forEachSystem (
        system:
        let
          pkgs = import nixpkgs { inherit system; };
          jdk25 = pkgs.jdk25;
        in
        {
          default = pkgs.mkShell {
            packages = [
              jdk25
            ];

            env = {
              JAVA_HOME = "${jdk25.home}";
              JDK25_HOME = "${jdk25.home}";
            };

            shellHook = ''
              echo "kodegen dev shell: $(java -version 2>&1 | head -n 1)"
            '';
          };

          compilers = pkgs.mkShell {
            packages = [
              jdk25
              pkgs.kotlin
              pkgs.clang
              pkgs.rustc
              pkgs.zig
            ];

            env = {
              JAVA_HOME = "${jdk25.home}";
              JDK25_HOME = "${jdk25.home}";
            };

            shellHook = ''
              echo "kodegen compilers shell: $(java -version 2>&1 | head -n 1)"
            '';
          };
        }
      );
    };
}
