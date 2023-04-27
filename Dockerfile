FROM postgres:latest

RUN localedef -i hu_HU -c -f UTF-8 -A /usr/share/locale/locale.alias hu_HU.UTF-8

ENV LANG hu_HU.utf8
ENV LC_COLLATE hu_HU.utf8
ENV LC_CTYPE hu_HU.utf8
